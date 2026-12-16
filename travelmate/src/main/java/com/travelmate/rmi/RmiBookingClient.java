package com.travelmate.rmi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.rmi.ConnectException;
import java.rmi.NoSuchObjectException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;

/**
 * RMI Client giao tiếp với RoomReservationRemote qua Java RMI Stub + Java Serialization.
 */
@Component
public class RmiBookingClient {

    private static final Logger log = LoggerFactory.getLogger(RmiBookingClient.class);

    private final RmiServerLifecycleManager lifecycleManager;
    private volatile RoomReservationRemote cachedStub;

    public RmiBookingClient(RmiServerLifecycleManager lifecycleManager) {
        this.lifecycleManager = lifecycleManager;
    }

    public RoomReservationResult acquireReservation(RoomReservationRequest request) {
        if (!lifecycleManager.isEnabled()) {
            throw new IllegalStateException("RMI booking coordinator is disabled");
        }
        try {
            return lookupOrReuseStub().acquireReservation(request);
        } catch (ConnectException | NoSuchObjectException staleOrTransient) {
            cachedStub = null;
            try {
                return lookupOrReuseStub().acquireReservation(request);
            } catch (Exception retryEx) {
                log.error("[RMI Client] Lỗi kết nối RMI Server sau khi thử lại: {}", retryEx.getMessage(), retryEx);
                throw new IllegalStateException("Không thể kết nối dịch vụ điều phối đặt phòng RMI: " + retryEx.getMessage(), retryEx);
            }
        } catch (Exception ex) {
            log.error("[RMI Client] Lỗi gọi RMI acquireReservation: {}", ex.getMessage(), ex);
            throw new IllegalStateException("Lỗi giao tiếp dịch vụ đặt phòng RMI: " + ex.getMessage(), ex);
        }
    }

    public boolean releaseReservation(RoomReservationReleaseRequest releaseRequest) {
        if (!lifecycleManager.isEnabled() || releaseRequest == null) {
            return false;
        }
        try {
            return lookupOrReuseStub().releaseReservation(releaseRequest);
        } catch (ConnectException | NoSuchObjectException staleOrTransient) {
            cachedStub = null;
            try {
                return lookupOrReuseStub().releaseReservation(releaseRequest);
            } catch (Exception retryEx) {
                log.warn("[RMI Client] Không thể release lease {} qua RMI (lease sẽ tự hết hạn theo TTL): {}",
                        releaseRequest.getReservationToken(), retryEx.getMessage());
                return false;
            }
        } catch (Exception ex) {
            log.warn("[RMI Client] Lỗi release lease {} qua RMI: {}",
                    releaseRequest.getReservationToken(), ex.getMessage());
            return false;
        }
    }

    public CompositeTripReservationResult acquireCompositeReservation(CompositeTripReservationRequest request) {
        if (request == null || !lifecycleManager.isEnabled()) {
            return null;
        }
        try {
            return lookupOrReuseStub().acquireCompositeReservation(request);
        } catch (ConnectException | NoSuchObjectException staleOrTransient) {
            cachedStub = null;
            try {
                return lookupOrReuseStub().acquireCompositeReservation(request);
            } catch (Exception retryEx) {
                log.error("[RMI Client] Lỗi retry acquireCompositeReservation: {}", retryEx.getMessage(), retryEx);
                throw new IllegalStateException("Lỗi giao tiếp dịch vụ đặt Tour/Combo RMI: " + retryEx.getMessage(), retryEx);
            }
        } catch (Exception ex) {
            log.error("[RMI Client] Lỗi gọi RMI acquireCompositeReservation: {}", ex.getMessage(), ex);
            throw new IllegalStateException("Lỗi giao tiếp dịch vụ đặt Tour/Combo RMI: " + ex.getMessage(), ex);
        }
    }

    public boolean releaseCompositeReservation(CompositeTripReleaseRequest releaseRequest) {
        if (!lifecycleManager.isEnabled() || releaseRequest == null) {
            return false;
        }
        try {
            return lookupOrReuseStub().releaseCompositeReservation(releaseRequest);
        } catch (ConnectException | NoSuchObjectException staleOrTransient) {
            cachedStub = null;
            try {
                return lookupOrReuseStub().releaseCompositeReservation(releaseRequest);
            } catch (Exception retryEx) {
                log.warn("[RMI Client] Không thể release composite lease {} qua RMI: {}",
                        releaseRequest.getCompositeReservationToken(), retryEx.getMessage());
                return false;
            }
        } catch (Exception ex) {
            log.warn("[RMI Client] Lỗi release composite lease {}: {}",
                    releaseRequest.getCompositeReservationToken(), ex.getMessage());
            return false;
        }
    }

    public RoomContentionStats getContentionStats() {
        if (!lifecycleManager.isEnabled()) {
            return null;
        }
        try {
            return lookupOrReuseStub().getContentionStats();
        } catch (Exception ex) {
            cachedStub = null;
            try {
                return lookupOrReuseStub().getContentionStats();
            } catch (Exception retryEx) {
                log.warn("[RMI Client] Không lấy được thống kê RMI: {}", retryEx.getMessage());
                return null;
            }
        }
    }

    private RoomReservationRemote lookupOrReuseStub() throws RemoteException, NotBoundException {
        RoomReservationRemote stub = cachedStub;
        if (stub == null) {
            synchronized (this) {
                stub = cachedStub;
                if (stub == null) {
                    Registry registry = LocateRegistry.getRegistry(
                            lifecycleManager.getHost(),
                            lifecycleManager.getActivePort()
                    );
                    stub = (RoomReservationRemote) registry.lookup(RoomReservationRemote.BINDING_NAME);
                    cachedStub = stub;
                }
            }
        }
        return stub;
    }

    public boolean isEnabled() {
        return lifecycleManager.isEnabled();
    }
}
