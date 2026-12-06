package com.travelmate.rmi;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ServerSocket;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;
import java.rmi.server.UnicastRemoteObject;

/**
 * Quản lý vòng đời Embedded Java RMI Server + Registry trong Spring Boot.
 * Hỗ trợ:
 *   - mode=embedded: tự khởi động RMI Registry và export RoomReservationRemote.
 *   - mode=remote: kết nối tới RMI Server chạy độc lập qua host:port.
 *   - Spring Boot DevTools hot-reload trong cùng JVM & fallback cổng trống khi chạy test song song.
 */
@Component
public class RmiServerLifecycleManager {

    private static final Logger log = LoggerFactory.getLogger(RmiServerLifecycleManager.class);
    private static final String JVM_REGISTRY_PROP_PREFIX = "travelmate.rmi.registry.created.";

    private final SpringRoomInventoryReader inventoryReader;
    private final TourDepartureInventoryReader tourInventoryReader;
    private final boolean enabled;
    private final String mode;
    private final String host;
    private final int configuredPort;
    private final long leaseTimeoutMs;
    private final long waitTimeoutMs;

    private Registry registry;
    private RoomReservationRmiServiceImpl exportedService;
    private int activePort;
    private boolean registryRunning;

    public RmiServerLifecycleManager(
            SpringRoomInventoryReader inventoryReader,
            @Value("${travelmate.rmi.enabled:true}") boolean enabled,
            @Value("${travelmate.rmi.mode:embedded}") String mode,
            @Value("${travelmate.rmi.host:127.0.0.1}") String host,
            @Value("${travelmate.rmi.port:1099}") int configuredPort,
            @Value("${travelmate.rmi.lease-timeout-ms:15000}") long leaseTimeoutMs,
            @Value("${travelmate.rmi.wait-timeout-ms:10000}") long waitTimeoutMs) {
        this(inventoryReader, null, enabled, mode, host, configuredPort, leaseTimeoutMs, waitTimeoutMs);
    }

    @Autowired
    public RmiServerLifecycleManager(
            SpringRoomInventoryReader inventoryReader,
            TourDepartureInventoryReader tourInventoryReader,
            @Value("${travelmate.rmi.enabled:true}") boolean enabled,
            @Value("${travelmate.rmi.mode:embedded}") String mode,
            @Value("${travelmate.rmi.host:127.0.0.1}") String host,
            @Value("${travelmate.rmi.port:1099}") int configuredPort,
            @Value("${travelmate.rmi.lease-timeout-ms:15000}") long leaseTimeoutMs,
            @Value("${travelmate.rmi.wait-timeout-ms:10000}") long waitTimeoutMs) {
        this.inventoryReader = inventoryReader;
        this.tourInventoryReader = tourInventoryReader;
        this.enabled = enabled;
        this.mode = mode != null ? mode.trim().toLowerCase() : "embedded";
        this.host = (host != null && !host.isBlank()) ? host.trim() : "127.0.0.1";
        this.configuredPort = configuredPort;
        this.leaseTimeoutMs = leaseTimeoutMs;
        this.waitTimeoutMs = waitTimeoutMs;
        this.activePort = configuredPort;
    }

    @PostConstruct
    public void start() {
        if (!enabled) {
            log.info("[RMI Server] Disabled by configuration (travelmate.rmi.enabled=false)");
            return;
        }
        if ("remote".equals(mode)) {
            this.activePort = configuredPort;
            this.registryRunning = true;
            log.info("[RMI Client] Configured in remote mode targeting rmi://{}:{}/{}",
                    host, activePort, RoomReservationRemote.BINDING_NAME);
            return;
        }

        if (System.getProperty("java.rmi.server.hostname") == null
                || System.getProperty("java.rmi.server.hostname").isBlank()) {
            System.setProperty("java.rmi.server.hostname", host);
        }

        try {
            int portToBind = resolveEmbeddedPort();
            Registry reg = obtainOrCreateRegistry(portToBind);
            RoomReservationRmiServiceImpl service = new RoomReservationRmiServiceImpl(
                    inventoryReader,
                    tourInventoryReader,
                    "travelmate-embedded-rmi-" + activePort,
                    RoomReservationRemote.BINDING_NAME,
                    leaseTimeoutMs,
                    waitTimeoutMs
            );
            reg.rebind(RoomReservationRemote.BINDING_NAME, service);
            this.registry = reg;
            this.exportedService = service;
            this.registryRunning = true;
            log.info("[RMI Server] Embedded Java RMI Registry & Serialization coordinator bound at rmi://{}:{}/{}",
                    host, activePort, RoomReservationRemote.BINDING_NAME);
        } catch (Exception e) {
            this.registryRunning = false;
            throw new IllegalStateException("Không thể khởi động Java RMI Server trên cổng " + activePort, e);
        }
    }

    @PreDestroy
    public void stop() {
        if (exportedService != null) {
            try {
                if (registry != null) {
                    registry.unbind(RoomReservationRemote.BINDING_NAME);
                }
            } catch (Exception ignored) {
                // Best-effort unbind on shutdown/reload
            }
            try {
                UnicastRemoteObject.unexportObject(exportedService, true);
                log.info("[RMI Server] Unexported RoomReservationRemote cleanly (port={})", activePort);
            } catch (Exception e) {
                log.debug("[RMI Server] Error unexporting RMI service: {}", e.getMessage());
            }
            exportedService = null;
        }
    }

    private int resolveEmbeddedPort() throws IOException {
        if (configuredPort <= 0) {
            return findFreePort();
        }
        return configuredPort;
    }

    private Registry obtainOrCreateRegistry(int port) throws Exception {
        String markerProp = JVM_REGISTRY_PROP_PREFIX + port;
        if ("true".equals(System.getProperty(markerProp))) {
            this.activePort = port;
            return LocateRegistry.getRegistry(host, port);
        }
        try {
            Registry created = LocateRegistry.createRegistry(port);
            System.setProperty(markerProp, "true");
            this.activePort = port;
            return created;
        } catch (ExportException portInUseByOtherProcess) {
            // Port held by an external JVM (e.g. dev server running while running integration tests)
            int ephemeral = findFreePort();
            Registry created = LocateRegistry.createRegistry(ephemeral);
            System.setProperty(JVM_REGISTRY_PROP_PREFIX + ephemeral, "true");
            this.activePort = ephemeral;
            log.warn("[RMI Server] Port {} đã được tiến trình khác sử dụng; chuyển sang cổng cục bộ {} cho context này.",
                    port, ephemeral);
            return created;
        }
    }

    private int findFreePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            socket.setReuseAddress(true);
            return socket.getLocalPort();
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isRegistryRunning() {
        return registryRunning;
    }

    public String getHost() {
        return host;
    }

    public int getActivePort() {
        return activePort;
    }

    public String getMode() {
        return mode;
    }
}
