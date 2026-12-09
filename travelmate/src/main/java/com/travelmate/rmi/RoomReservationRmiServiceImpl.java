package com.travelmate.rmi;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.rmi.RemoteException;
import java.rmi.server.RMIServerSocketFactory;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Triển khai Java RMI Server điều phối tranh chấp đặt phòng bằng FIFO Semaphore + Serialization.
 *
 * Cơ chế hoạt động khi 2+ khách nhấn đặt cùng 1 phòng cuối đồng thời:
 *   1. RMI Client tuần tự hóa (Serialize) RoomReservationRequest gửi qua TCP đến RMI Server.
 *   2. Theo từng roomId, các request tranh chấp đi qua hàng đợi công bằng FIFO (Semaphore(1, true)).
 *   3. Người nhấn đặt trước giữ quyền trước -> kiểm tra còn phòng -> cấp lease PROCEED_TO_PAYMENT
 *      để tiếp tục tạo Booking/Payment và bước sang thanh toán VNPAY.
 *   4. Sau khi DB commit xong (hoặc hủy/lỗi), RMI lease được giải phóng; người đến sau
 *      nhận kết quả tuần tự hóa SOLD_OUT ("Đã hết phòng") mà không gây double-booking hay deadlock.
 */
public class RoomReservationRmiServiceImpl extends UnicastRemoteObject implements RoomReservationRemote {

    private static final long serialVersionUID = 1L;
    private static final Logger log = LoggerFactory.getLogger(RoomReservationRmiServiceImpl.class);
    private static final DateTimeFormatter VN_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final int MAX_RECENT_EVENTS = 40;
    private static final long RECENT_CONTENTION_WINDOW_MS = 5_000L;

    private final transient RoomInventoryReader inventoryReader;
    private final transient TourDepartureInventoryReader tourInventoryReader;
    private final String serverNodeId;
    private final String bindingName;
    private final long leaseTimeoutMs;
    private final long waitTimeoutMs;

    private final ConcurrentHashMap<Long, RoomLockSlot> roomSlots = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, TourLockSlot> tourSlots = new ConcurrentHashMap<>();
    private final AtomicLong totalRequests = new AtomicLong(0);
    private final AtomicLong totalProceedToPayment = new AtomicLong(0);
    private final AtomicLong totalSoldOutBlocked = new AtomicLong(0);
    private final AtomicLong totalContentionEvents = new AtomicLong(0);
    private final Deque<RoomContentionEvent> recentEvents = new ArrayDeque<>();
    private final ReentrantLock eventsLock = new ReentrantLock();

    public RoomReservationRmiServiceImpl(RoomInventoryReader inventoryReader,
                                         String serverNodeId,
                                         String bindingName,
                                         long leaseTimeoutMs,
                                         long waitTimeoutMs) throws RemoteException {
        this(inventoryReader, null, serverNodeId, bindingName, leaseTimeoutMs, waitTimeoutMs);
    }

    public RoomReservationRmiServiceImpl(RoomInventoryReader inventoryReader,
                                         TourDepartureInventoryReader tourInventoryReader,
                                         String serverNodeId,
                                         String bindingName,
                                         long leaseTimeoutMs,
                                         long waitTimeoutMs) throws RemoteException {
        this(inventoryReader, tourInventoryReader, serverNodeId, bindingName, leaseTimeoutMs, waitTimeoutMs, 0, null);
    }

    public RoomReservationRmiServiceImpl(RoomInventoryReader inventoryReader,
                                         TourDepartureInventoryReader tourInventoryReader,
                                         String serverNodeId,
                                         String bindingName,
                                         long leaseTimeoutMs,
                                         long waitTimeoutMs,
                                         int exportPort,
                                         RMIServerSocketFactory serverSocketFactory) throws RemoteException {
        super(exportPort, null, serverSocketFactory);
        this.inventoryReader = Objects.requireNonNull(inventoryReader, "inventoryReader must not be null");
        this.tourInventoryReader = tourInventoryReader;
        this.serverNodeId = serverNodeId != null ? serverNodeId : "travelmate-rmi-node";
        this.bindingName = bindingName != null ? bindingName : BINDING_NAME;
        this.leaseTimeoutMs = Math.max(2_000L, leaseTimeoutMs);
        this.waitTimeoutMs = Math.max(1_000L, waitTimeoutMs);
    }

    @Override
    public RoomReservationResult acquireReservation(RoomReservationRequest request) throws RemoteException {
        validateRequest(request);
        totalRequests.incrementAndGet();

        RoomLockSlot slot = roomSlots.computeIfAbsent(request.getRoomId(), id -> new RoomLockSlot());
        evictExpiredLeaseIfAny(slot, request.getRoomId());

        int atGateNow = slot.concurrentAtGate.incrementAndGet();
        boolean acquired = false;
        boolean permitKeptForCommit = false;

        try {
            slot.leaseStateLock.lock();
            try {
                if (atGateNow > slot.peakAtGate) {
                    slot.peakAtGate = atGateNow;
                }
            } finally {
                slot.leaseStateLock.unlock();
            }

            acquired = slot.permit.tryAcquire(waitTimeoutMs, TimeUnit.MILLISECONDS);
            if (!acquired) {
                totalSoldOutBlocked.incrementAndGet();
                totalContentionEvents.incrementAndGet();
                String msg = "⚠️ Đã hết phòng hoặc hệ thống đang xử lý tranh chấp cho \""
                        + request.getRoomName() + "\". Vui lòng thử lại!";
                recordEvent(request, RoomReservationOutcome.SOLD_OUT, 0, 0, atGateNow, msg);
                return RoomReservationResult.soldOut(
                        request.getRequestId(),
                        request.getRoomId(),
                        0,
                        true,
                        atGateNow,
                        msg,
                        serverNodeId
                );
            }

            int availableForRange;
            if (request.isUseFallbackHintOnly() && request.getFallbackAvailableHint() != null) {
                availableForRange = Math.max(0, request.getFallbackAvailableHint());
            } else {
                availableForRange = Math.max(0,
                        inventoryReader.getAvailableForRange(
                                request.getRoomId(), request.getCheckIn(), request.getCheckOut()));
            }

            int competingCount;
            boolean recentOverlappingGrant;
            slot.leaseStateLock.lock();
            try {
                competingCount = Math.max(slot.peakAtGate, slot.concurrentAtGate.get());
                recentOverlappingGrant = hasRecentOverlappingGrant(slot, request.getCheckIn(), request.getCheckOut());
            } finally {
                slot.leaseStateLock.unlock();
            }
            boolean contentionDetected = competingCount > 1 || recentOverlappingGrant;

            if (availableForRange < request.getRequestedQuantity()) {
                totalSoldOutBlocked.incrementAndGet();
                if (contentionDetected) {
                    totalContentionEvents.incrementAndGet();
                }
                String soldOutMsg = buildSoldOutMessage(request, availableForRange);
                if (contentionDetected) {
                    log.info("[RMI Server][SOLD_OUT] Chan tranh chap: roomId={}, req={}, con={}, yeuCau={}",
                            request.getRoomId(), request.getRequestId(),
                            availableForRange, request.getRequestedQuantity());
                }
                recordEvent(request, RoomReservationOutcome.SOLD_OUT,
                        availableForRange, availableForRange,
                        contentionDetected ? Math.max(2, competingCount) : competingCount,
                        soldOutMsg);

                return RoomReservationResult.soldOut(
                        request.getRequestId(),
                        request.getRoomId(),
                        availableForRange,
                        contentionDetected,
                        competingCount,
                        soldOutMsg,
                        serverNodeId
                );
            }

            // Còn đủ phòng -> cấp lease tạm để Transaction DB commit và đưa khách sang thanh toán
            String token = UUID.randomUUID().toString();
            int remainingAfter = Math.max(0, availableForRange - request.getRequestedQuantity());
            long now = System.currentTimeMillis();

            slot.leaseStateLock.lock();
            try {
                slot.currentLease = new ActiveLease(
                        token,
                        request.getCheckIn(),
                        request.getCheckOut(),
                        request.getRequestedQuantity(),
                        now,
                        now + leaseTimeoutMs
                );
            } finally {
                slot.leaseStateLock.unlock();
            }

            totalProceedToPayment.incrementAndGet();
            if (contentionDetected) {
                log.info("[RMI Server][PROCEED_TO_PAYMENT] Nguoi nhan dat truoc thang tranh chap: roomId={}, req={}, con={} -> {}, competitors={}",
                        request.getRoomId(), request.getRequestId(),
                        availableForRange, remainingAfter, competingCount);
            }

            String okMsg = "Giữ chỗ thành công qua RMI Server. Tiếp tục bước thanh toán.";
            recordEvent(request, RoomReservationOutcome.PROCEED_TO_PAYMENT,
                    availableForRange, remainingAfter, competingCount, okMsg);

            permitKeptForCommit = true;
            return RoomReservationResult.proceedToPayment(
                    request.getRequestId(),
                    request.getRoomId(),
                    token,
                    availableForRange,
                    remainingAfter,
                    contentionDetected,
                    competingCount,
                    okMsg,
                    serverNodeId
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RemoteException("RMI server interrupted while acquiring room reservation lock", e);
        } finally {
            if (!permitKeptForCommit) {
                if (acquired) {
                    slot.permit.release();
                }
                decrementAtGateCleanly(slot);
            }
        }
    }

    @Override
    public boolean releaseReservation(RoomReservationReleaseRequest releaseRequest) throws RemoteException {
        if (releaseRequest == null || releaseRequest.getRoomId() == null || releaseRequest.getReservationToken() == null) {
            return false;
        }
        RoomLockSlot slot = roomSlots.get(releaseRequest.getRoomId());
        if (slot == null) {
            return false;
        }

        boolean releasedOwnLease = false;
        slot.leaseStateLock.lock();
        try {
            if (slot.currentLease != null && slot.currentLease.token.equals(releaseRequest.getReservationToken())) {
                ActiveLease completedLease = slot.currentLease;
                slot.currentLease = null;
                if (releaseRequest.isCommitted()) {
                    slot.lastCommittedGrantAtMs = System.currentTimeMillis();
                    slot.lastCommittedCheckIn = completedLease.checkIn;
                    slot.lastCommittedCheckOut = completedLease.checkOut;
                }
                releasedOwnLease = true;
                int remainingAtGate = slot.concurrentAtGate.decrementAndGet();
                if (remainingAtGate <= 0) {
                    slot.concurrentAtGate.set(0);
                    slot.peakAtGate = 0;
                }
                slot.permit.release();
            }
        } finally {
            slot.leaseStateLock.unlock();
        }
        return releasedOwnLease;
    }

    @Override
    public CompositeTripReservationResult acquireCompositeReservation(CompositeTripReservationRequest request)
            throws RemoteException {
        if (request == null || request.getTourDepartureId() == null) {
            throw new RemoteException("CompositeTripReservationRequest and tourDepartureId must not be null");
        }
        if (request.getRequestedGuests() <= 0) {
            throw new RemoteException("Requested guests must be > 0");
        }

        totalRequests.incrementAndGet();

        // Canonical lock acquisition order to prevent deadlocks:
        // 1) TourDeparture lock (tourSlots)
        // 2) Distinct Room locks sorted ascending by roomId (roomSlots - shared with standalone booking)
        Long departureId = request.getTourDepartureId();
        TourLockSlot tourSlot = tourSlots.computeIfAbsent(departureId, id -> new TourLockSlot());
        evictExpiredTourLeaseIfAny(tourSlot, departureId);

        List<CompositeStayHoldItem> stayItems = request.getStayItems() != null ? request.getStayItems() : List.of();
        List<Long> distinctRoomIds = stayItems.stream()
                .map(CompositeStayHoldItem::getRoomId)
                .filter(Objects::nonNull)
                .distinct()
                .sorted()
                .toList();

        boolean tourPermitAcquired = false;
        List<Long> acquiredRoomIds = new ArrayList<>();
        boolean keepPermitsForCommit = false;

        try {
            tourSlot.concurrentAtGate.incrementAndGet();
            tourPermitAcquired = tourSlot.permit.tryAcquire(waitTimeoutMs, TimeUnit.MILLISECONDS);
            if (!tourPermitAcquired) {
                totalSoldOutBlocked.incrementAndGet();
                return CompositeTripReservationResult.soldOut(
                        request.getRequestId(), 0, true, 1,
                        "LOCK_TIMEOUT", departureId,
                        "⚠️ Hệ thống đang xử lý nhiều yêu cầu cho lịch khởi hành "
                                + request.getDepartureCode() + ". Vui lòng thử lại sau ít giây.",
                        serverNodeId
                );
            }
            evictExpiredTourLeaseIfAny(tourSlot, departureId);

            for (Long roomId : distinctRoomIds) {
                RoomLockSlot rSlot = roomSlots.computeIfAbsent(roomId, id -> new RoomLockSlot());
                evictExpiredLeaseIfAny(rSlot, roomId);
                rSlot.concurrentAtGate.incrementAndGet();
                boolean roomPermit = rSlot.permit.tryAcquire(waitTimeoutMs, TimeUnit.MILLISECONDS);
                if (!roomPermit) {
                    decrementAtGateCleanly(rSlot);
                    totalSoldOutBlocked.incrementAndGet();
                    return CompositeTripReservationResult.soldOut(
                            request.getRequestId(), 0, true, 1,
                            "LOCK_TIMEOUT", roomId,
                            "⚠️ Hệ thống đang bận giữ phòng #" + roomId + ". Vui lòng thử lại.",
                            serverNodeId
                    );
                }
                acquiredRoomIds.add(roomId);
                evictExpiredLeaseIfAny(rSlot, roomId);
            }

            // 1. Validate Tour Departure slots from DB or test fallback hint
            int tourAvail = resolveTourSlotsAvailable(request);
            int tourAfter = Math.max(0, tourAvail - request.getRequestedGuests());
            boolean contention = tourSlot.concurrentAtGate.get() > 1
                    || tourSlot.recentGrantedContentionWindow();

            for (Long rid : distinctRoomIds) {
                RoomLockSlot rs = roomSlots.get(rid);
                if (rs != null && (rs.concurrentAtGate.get() > 1 || rs.peakAtGate > 1)) {
                    contention = true;
                }
            }

            if (tourAvail < request.getRequestedGuests()) {
                totalSoldOutBlocked.incrementAndGet();
                if (contention) {
                    totalContentionEvents.incrementAndGet();
                }
                String msg = tourAvail <= 0
                        ? "⚠️ Đã hết suất tour! Lịch khởi hành " + request.getDepartureCode() + " đã hết chỗ."
                        : "⚠️ Không đủ suất tour! Lịch khởi hành " + request.getDepartureCode()
                                + " chỉ còn " + tourAvail + " chỗ cho " + request.getRequestedGuests() + " khách.";
                return CompositeTripReservationResult.soldOut(
                        request.getRequestId(), tourAvail, contention,
                        Math.max(1, tourSlot.concurrentAtGate.get()),
                        "TOUR_DEPARTURE", departureId, msg, serverNodeId
                );
            }

            // 2. Validate ALL stay segments (aggregate overlapping requests for identical roomId)
            Map<Long, Integer> requestedTotalByRoom = new LinkedHashMap<>();
            for (CompositeStayHoldItem item : stayItems) {
                requestedTotalByRoom.merge(item.getRoomId(), item.getRequestedQuantity(), Integer::sum);
            }

            for (CompositeStayHoldItem item : stayItems) {
                int roomAvail = resolveCompositeRoomAvailable(request, item);
                int needQty = requestedTotalByRoom.getOrDefault(item.getRoomId(), item.getRequestedQuantity());
                if (roomAvail < needQty) {
                    totalSoldOutBlocked.incrementAndGet();
                    if (contention) {
                        totalContentionEvents.incrementAndGet();
                    }
                    RoomReservationRequest pseudoReq = new RoomReservationRequest(
                            request.getRequestId(), item.getRoomId(), item.getRoomName(), "phòng",
                            item.getCheckIn(), item.getCheckOut(), needQty,
                            request.getRequesterKey(), request.getBookingSource(),
                            item.getFallbackAvailableHint(), request.isUseFallbackHintOnly(),
                            request.getRequestedAtEpochMs());
                    String soldOutMsg = buildSoldOutMessage(pseudoReq, roomAvail);
                    recordEvent(pseudoReq, RoomReservationOutcome.SOLD_OUT, roomAvail, roomAvail,
                            contention ? 2 : 1, soldOutMsg);
                    return CompositeTripReservationResult.soldOut(
                            request.getRequestId(), tourAvail, contention,
                            contention ? 2 : 1,
                            "ROOM", item.getRoomId(), soldOutMsg, serverNodeId
                    );
                }
            }

            // 3. ALL resources available -> register composite lease across tour + all rooms
            String token = UUID.randomUUID().toString();
            long now = System.currentTimeMillis();
            long expiresAt = now + leaseTimeoutMs;

            tourSlot.leaseStateLock.lock();
            try {
                tourSlot.currentLease = new TourActiveLease(token, request.getRequestedGuests(), now, expiresAt);
            } finally {
                tourSlot.leaseStateLock.unlock();
            }

            Map<Long, CompositeStayHoldItem> firstItemByRoom = new LinkedHashMap<>();
            for (CompositeStayHoldItem item : stayItems) {
                firstItemByRoom.putIfAbsent(item.getRoomId(), item);
            }
            for (Long rid : distinctRoomIds) {
                RoomLockSlot rSlot = roomSlots.get(rid);
                CompositeStayHoldItem sample = firstItemByRoom.get(rid);
                int qty = requestedTotalByRoom.getOrDefault(rid, 1);
                rSlot.leaseStateLock.lock();
                try {
                    rSlot.currentLease = new ActiveLease(
                            token, sample.getCheckIn(), sample.getCheckOut(), qty, now, expiresAt);
                } finally {
                    rSlot.leaseStateLock.unlock();
                }
            }

            totalProceedToPayment.incrementAndGet();
            if (contention) {
                totalContentionEvents.incrementAndGet();
            }
            keepPermitsForCommit = true;
            return CompositeTripReservationResult.proceed(
                    request.getRequestId(), token, tourAvail, tourAfter, contention,
                    Math.max(1, tourSlot.concurrentAtGate.get()),
                    "Giữ đồng bộ suất tour " + request.getDepartureCode() + " và " + stayItems.size() + " chặng phòng thành công.",
                    serverNodeId
            );
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            throw new RemoteException("RMI server interrupted while acquiring composite trip lock", ie);
        } finally {
            if (!keepPermitsForCommit) {
                for (int i = acquiredRoomIds.size() - 1; i >= 0; i--) {
                    RoomLockSlot rs = roomSlots.get(acquiredRoomIds.get(i));
                    if (rs != null) {
                        rs.permit.release();
                        decrementAtGateCleanly(rs);
                    }
                }
                if (tourPermitAcquired) {
                    tourSlot.permit.release();
                }
                decrementTourAtGateCleanly(tourSlot);
            }
        }
    }

    @Override
    public boolean releaseCompositeReservation(CompositeTripReleaseRequest releaseRequest) throws RemoteException {
        if (releaseRequest == null || releaseRequest.getCompositeReservationToken() == null) {
            return false;
        }
        String token = releaseRequest.getCompositeReservationToken();
        boolean anyReleased = false;

        // Release in reverse canonical order: rooms descending, then tour departure
        List<Long> roomIds = releaseRequest.getRoomIds() != null
                ? releaseRequest.getRoomIds().stream().distinct().sorted(Comparator.reverseOrder()).toList()
                : List.of();

        for (Long rid : roomIds) {
            RoomLockSlot slot = roomSlots.get(rid);
            if (slot == null) {
                continue;
            }
            boolean releasedRoom = false;
            slot.leaseStateLock.lock();
            try {
                if (slot.currentLease != null && token.equals(slot.currentLease.token)) {
                    ActiveLease completed = slot.currentLease;
                    slot.currentLease = null;
                    if (releaseRequest.isCommitted()) {
                        slot.lastCommittedGrantAtMs = System.currentTimeMillis();
                        slot.lastCommittedCheckIn = completed.checkIn;
                        slot.lastCommittedCheckOut = completed.checkOut;
                    }
                    releasedRoom = true;
                    anyReleased = true;
                }
            } finally {
                slot.leaseStateLock.unlock();
            }
            if (releasedRoom) {
                slot.permit.release();
                decrementAtGateCleanly(slot);
            }
        }

        TourLockSlot tSlot = releaseRequest.getTourDepartureId() != null
                ? tourSlots.get(releaseRequest.getTourDepartureId()) : null;
        if (tSlot != null) {
            boolean releasedTour = false;
            tSlot.leaseStateLock.lock();
            try {
                if (tSlot.currentLease != null && token.equals(tSlot.currentLease.token)) {
                    tSlot.currentLease = null;
                    if (releaseRequest.isCommitted()) {
                        tSlot.lastCommittedGrantAtMs = System.currentTimeMillis();
                    }
                    releasedTour = true;
                    anyReleased = true;
                }
            } finally {
                tSlot.leaseStateLock.unlock();
            }
            if (releasedTour) {
                tSlot.permit.release();
                decrementTourAtGateCleanly(tSlot);
            }
        }
        return anyReleased;
    }

    @Override
    public RoomContentionStats getContentionStats() throws RemoteException {
        int activeLeases = 0;
        for (RoomLockSlot slot : roomSlots.values()) {
            if (slot.currentLease != null) {
                activeLeases++;
            }
        }
        List<RoomContentionEvent> snapshot;
        eventsLock.lock();
        try {
            snapshot = new ArrayList<>(recentEvents);
        } finally {
            eventsLock.unlock();
        }
        return new RoomContentionStats(
                serverNodeId,
                bindingName,
                totalRequests.get(),
                totalProceedToPayment.get(),
                totalSoldOutBlocked.get(),
                totalContentionEvents.get(),
                activeLeases,
                snapshot
        );
    }

    @Override
    public String ping() throws RemoteException {
        return "PONG:" + serverNodeId + ":" + bindingName;
    }

    private void validateRequest(RoomReservationRequest request) throws RemoteException {
        if (request == null || request.getRoomId() == null) {
            throw new RemoteException("Invalid RoomReservationRequest: missing roomId");
        }
        if (request.getCheckIn() == null || request.getCheckOut() == null
                || !request.getCheckOut().isAfter(request.getCheckIn())) {
            throw new RemoteException("Invalid RoomReservationRequest: invalid checkIn/checkOut");
        }
        if (request.getRequestedQuantity() < 1) {
            throw new RemoteException("Invalid RoomReservationRequest: requestedQuantity < 1");
        }
    }

    private void evictExpiredLeaseIfAny(RoomLockSlot slot, Long roomId) {
        long now = System.currentTimeMillis();
        slot.leaseStateLock.lock();
        try {
            if (slot.currentLease != null && now > slot.currentLease.expiresAtMs) {
                log.warn("[RMI Server] Lease qua han {}ms duoc thu hoi tu dong cho roomId={}, token={}",
                        leaseTimeoutMs, roomId, slot.currentLease.token);
                slot.currentLease = null;
                slot.permit.release();
                int remainingAtGate = slot.concurrentAtGate.decrementAndGet();
                if (remainingAtGate <= 0) {
                    slot.concurrentAtGate.set(0);
                    slot.peakAtGate = 0;
                }
            }
        } finally {
            slot.leaseStateLock.unlock();
        }
    }

    private void decrementAtGateCleanly(RoomLockSlot slot) {
        slot.leaseStateLock.lock();
        try {
            int remainingAtGate = slot.concurrentAtGate.decrementAndGet();
            if (remainingAtGate <= 0) {
                slot.concurrentAtGate.set(0);
                slot.peakAtGate = 0;
            }
        } finally {
            slot.leaseStateLock.unlock();
        }
    }

    private boolean hasRecentOverlappingGrant(RoomLockSlot slot, LocalDate checkIn, LocalDate checkOut) {
        if (slot.lastCommittedGrantAtMs <= 0 || slot.lastCommittedCheckIn == null || slot.lastCommittedCheckOut == null) {
            return false;
        }
        boolean withinWindow = (System.currentTimeMillis() - slot.lastCommittedGrantAtMs) <= RECENT_CONTENTION_WINDOW_MS;
        boolean overlaps = slot.lastCommittedCheckIn.isBefore(checkOut)
                && slot.lastCommittedCheckOut.isAfter(checkIn);
        return withinWindow && overlaps;
    }

    private String buildSoldOutMessage(RoomReservationRequest request, int availableForRange) {
        String u = request.getUnitLabel();
        String uCap = "căn".equals(u) ? "Căn" : "Phòng";
        String ciStr = request.getCheckIn().format(VN_DATE);
        String coStr = request.getCheckOut().format(VN_DATE);
        if (availableForRange <= 0) {
            return "⚠️ Đã hết phòng! Rất tiếc, " + uCap + " \"" + request.getRoomName()
                    + "\" vừa hết chỗ cho khoảng ngày " + ciStr + " → " + coStr
                    + ". Vui lòng chọn ngày khác hoặc " + u + " khác!";
        }
        return "⚠️ Đã hết phòng theo số lượng yêu cầu! " + uCap + " \"" + request.getRoomName()
                + "\" chỉ còn " + availableForRange + " " + u + " trống cho khoảng ngày "
                + ciStr + " → " + coStr + ". Bạn đang yêu cầu " + request.getRequestedQuantity()
                + " " + u + " — vui lòng giảm số lượng hoặc chọn ngày khác!";
    }

    private void recordEvent(RoomReservationRequest request,
                             RoomReservationOutcome outcome,
                             int remainingBefore,
                             int remainingAfter,
                             int competingCount,
                             String message) {
        RoomContentionEvent event = new RoomContentionEvent(
                request.getRequestId(),
                request.getRoomId(),
                request.getRoomName(),
                request.getCheckIn(),
                request.getCheckOut(),
                outcome,
                remainingBefore,
                remainingAfter,
                competingCount,
                message,
                System.currentTimeMillis()
        );
        eventsLock.lock();
        try {
            recentEvents.addFirst(event);
            while (recentEvents.size() > MAX_RECENT_EVENTS) {
                recentEvents.removeLast();
            }
        } finally {
            eventsLock.unlock();
        }
    }

    private int resolveTourSlotsAvailable(CompositeTripReservationRequest request) {
        if (request.isUseFallbackHintOnly()) {
            return request.getFallbackTourSlotsHint() != null ? request.getFallbackTourSlotsHint() : 0;
        }
        if (tourInventoryReader != null) {
            return tourInventoryReader.getAvailableTourSlots(request.getTourDepartureId());
        }
        return request.getFallbackTourSlotsHint() != null ? request.getFallbackTourSlotsHint() : 0;
    }

    private int resolveCompositeRoomAvailable(CompositeTripReservationRequest request, CompositeStayHoldItem item) {
        if (request.isUseFallbackHintOnly()) {
            return item.getFallbackAvailableHint() != null ? item.getFallbackAvailableHint() : 0;
        }
        int dbAvail = inventoryReader.getAvailableForRange(item.getRoomId(), item.getCheckIn(), item.getCheckOut());
        return item.getFallbackAvailableHint() != null ? Math.min(dbAvail, item.getFallbackAvailableHint()) : dbAvail;
    }

    private void evictExpiredTourLeaseIfAny(TourLockSlot slot, Long departureId) {
        long now = System.currentTimeMillis();
        slot.leaseStateLock.lock();
        try {
            if (slot.currentLease != null && now > slot.currentLease.expiresAtMs) {
                log.warn("[RMI Server] Tour lease qua han {}ms duoc thu hoi cho departureId={}, token={}",
                        leaseTimeoutMs, departureId, slot.currentLease.token);
                slot.currentLease = null;
                slot.permit.release();
                int remaining = slot.concurrentAtGate.decrementAndGet();
                if (remaining <= 0) {
                    slot.concurrentAtGate.set(0);
                }
            }
        } finally {
            slot.leaseStateLock.unlock();
        }
    }

    private void decrementTourAtGateCleanly(TourLockSlot slot) {
        slot.leaseStateLock.lock();
        try {
            int remaining = slot.concurrentAtGate.decrementAndGet();
            if (remaining <= 0) {
                slot.concurrentAtGate.set(0);
            }
        } finally {
            slot.leaseStateLock.unlock();
        }
    }

    private static final class RoomLockSlot {
        final Semaphore permit = new Semaphore(1, true);
        final ReentrantLock leaseStateLock = new ReentrantLock();
        final AtomicInteger concurrentAtGate = new AtomicInteger(0);
        int peakAtGate = 0;
        ActiveLease currentLease = null;
        long lastCommittedGrantAtMs = 0L;
        LocalDate lastCommittedCheckIn = null;
        LocalDate lastCommittedCheckOut = null;
    }

    private record ActiveLease(
            String token,
            LocalDate checkIn,
            LocalDate checkOut,
            int quantity,
            long acquiredAtMs,
            long expiresAtMs
    ) {
    }

    private static final class TourLockSlot {
        final Semaphore permit = new Semaphore(1, true);
        final ReentrantLock leaseStateLock = new ReentrantLock();
        final AtomicInteger concurrentAtGate = new AtomicInteger(0);
        TourActiveLease currentLease = null;
        long lastCommittedGrantAtMs = 0L;

        boolean recentGrantedContentionWindow() {
            return lastCommittedGrantAtMs > 0
                    && (System.currentTimeMillis() - lastCommittedGrantAtMs) <= RECENT_CONTENTION_WINDOW_MS;
        }
    }

    private record TourActiveLease(
            String token,
            int requestedGuests,
            long acquiredAtMs,
            long expiresAtMs
    ) {
    }
}
