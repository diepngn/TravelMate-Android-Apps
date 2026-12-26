package com.travelmate.rmi;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.ExportException;
import java.rmi.server.RMIServerSocketFactory;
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
    private final int configuredObjectPort;
    private final long leaseTimeoutMs;
    private final long waitTimeoutMs;

    private Registry registry;
    private RoomReservationRmiServiceImpl exportedService;
    private int activePort;
    private int activeObjectPort;
    private boolean registryRunning;

    public RmiServerLifecycleManager(
            SpringRoomInventoryReader inventoryReader,
            @Value("${travelmate.rmi.enabled:true}") boolean enabled,
            @Value("${travelmate.rmi.mode:embedded}") String mode,
            @Value("${travelmate.rmi.host:127.0.0.1}") String host,
            @Value("${travelmate.rmi.port:1099}") int configuredPort,
            @Value("${travelmate.rmi.lease-timeout-ms:15000}") long leaseTimeoutMs,
            @Value("${travelmate.rmi.wait-timeout-ms:10000}") long waitTimeoutMs) {
        this(inventoryReader, null, enabled, mode, host, configuredPort, 1098, leaseTimeoutMs, waitTimeoutMs);
    }

    @Autowired
    public RmiServerLifecycleManager(
            SpringRoomInventoryReader inventoryReader,
            TourDepartureInventoryReader tourInventoryReader,
            @Value("${travelmate.rmi.enabled:true}") boolean enabled,
            @Value("${travelmate.rmi.mode:embedded}") String mode,
            @Value("${travelmate.rmi.host:127.0.0.1}") String host,
            @Value("${travelmate.rmi.port:1099}") int configuredPort,
            @Value("${travelmate.rmi.object-port:1098}") int configuredObjectPort,
            @Value("${travelmate.rmi.lease-timeout-ms:15000}") long leaseTimeoutMs,
            @Value("${travelmate.rmi.wait-timeout-ms:10000}") long waitTimeoutMs) {
        this.inventoryReader = inventoryReader;
        this.tourInventoryReader = tourInventoryReader;
        this.enabled = enabled;
        this.mode = mode != null ? mode.trim().toLowerCase() : "embedded";
        this.host = (host != null && !host.isBlank()) ? host.trim() : "127.0.0.1";
        this.configuredPort = configuredPort;
        this.configuredObjectPort = configuredObjectPort;
        this.leaseTimeoutMs = leaseTimeoutMs;
        this.waitTimeoutMs = waitTimeoutMs;
        this.activePort = configuredPort;
        this.activeObjectPort = configuredObjectPort;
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
            RMIServerSocketFactory serverSocketFactory = LoopbackRmiServerSocketFactory.isLoopbackHost(host)
                    ? new LoopbackRmiServerSocketFactory(host)
                    : null;
            int portToBind = resolveEmbeddedPort();
            Registry reg = obtainOrCreateRegistry(portToBind, serverSocketFactory);
            int objectPortToUse = resolveObjectPort();
            RoomReservationRmiServiceImpl service = exportReservationService(objectPortToUse, serverSocketFactory);
            reg.rebind(RoomReservationRemote.BINDING_NAME, service);
            this.registry = reg;
            this.exportedService = service;
            this.registryRunning = true;
            log.info("[RMI Server] Embedded Java RMI Registry & Serialization coordinator bound at rmi://{}:{}/{} (objectPort={}, loopbackRestricted={})",
                    host, activePort, RoomReservationRemote.BINDING_NAME, activeObjectPort, serverSocketFactory != null);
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

    private int resolveObjectPort() throws IOException {
        if (configuredObjectPort <= 0) {
            return findFreePort();
        }
        return configuredObjectPort;
    }

    private RoomReservationRmiServiceImpl exportReservationService(
            int preferredObjectPort,
            RMIServerSocketFactory serverSocketFactory) throws Exception {
        try {
            this.activeObjectPort = preferredObjectPort;
            return new RoomReservationRmiServiceImpl(
                    inventoryReader,
                    tourInventoryReader,
                    "travelmate-embedded-rmi-" + activePort,
                    RoomReservationRemote.BINDING_NAME,
                    leaseTimeoutMs,
                    waitTimeoutMs,
                    preferredObjectPort,
                    serverSocketFactory
            );
        } catch (ExportException objectPortInUse) {
            int fallbackPort = findFreePort();
            this.activeObjectPort = fallbackPort;
            log.warn("[RMI Server] Object port {} đã được tiến trình khác sử dụng; chuyển sang cổng cục bộ {} cho context này.",
                    preferredObjectPort, fallbackPort);
            return new RoomReservationRmiServiceImpl(
                    inventoryReader,
                    tourInventoryReader,
                    "travelmate-embedded-rmi-" + activePort,
                    RoomReservationRemote.BINDING_NAME,
                    leaseTimeoutMs,
                    waitTimeoutMs,
                    fallbackPort,
                    serverSocketFactory
            );
        }
    }

    private Registry obtainOrCreateRegistry(int port, RMIServerSocketFactory serverSocketFactory) throws Exception {
        String markerProp = JVM_REGISTRY_PROP_PREFIX + port;
        if ("true".equals(System.getProperty(markerProp))) {
            this.activePort = port;
            return LocateRegistry.getRegistry(host, port);
        }
        try {
            Registry created = serverSocketFactory != null
                    ? LocateRegistry.createRegistry(port, null, serverSocketFactory)
                    : LocateRegistry.createRegistry(port);
            System.setProperty(markerProp, "true");
            this.activePort = port;
            return created;
        } catch (ExportException portInUseByOtherProcess) {
            // Port held by an external JVM (e.g. dev server running while running integration tests)
            int ephemeral = findFreePort();
            Registry created = serverSocketFactory != null
                    ? LocateRegistry.createRegistry(ephemeral, null, serverSocketFactory)
                    : LocateRegistry.createRegistry(ephemeral);
            System.setProperty(JVM_REGISTRY_PROP_PREFIX + ephemeral, "true");
            this.activePort = ephemeral;
            log.warn("[RMI Server] Port {} đã được tiến trình khác sử dụng; chuyển sang cổng cục bộ {} cho context này.",
                    port, ephemeral);
            return created;
        }
    }

    private int findFreePort() throws IOException {
        InetAddress bindAddr = LoopbackRmiServerSocketFactory.isLoopbackHost(host)
                ? InetAddress.getByName(host)
                : null;
        try (ServerSocket socket = bindAddr != null ? new ServerSocket(0, 50, bindAddr) : new ServerSocket(0)) {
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
