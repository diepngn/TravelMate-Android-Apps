package com.travelmate.rmi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.net.ServerSocket;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Java RMI Composite Lock — Khóa đa tài nguyên Tour + Multi-Room & Compensation")
class RmiCompositeTripSerializationTest {

    private int port;
    private Registry registry;
    private RoomReservationRmiServiceImpl serverImpl;
    private RoomReservationRemote clientStub;

    private final AtomicInteger tourSlots = new AtomicInteger(10);
    private final Map<Long, AtomicInteger> roomAvailMap = new ConcurrentHashMap<>();

    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("java.rmi.server.hostname", "127.0.0.1");
        try (ServerSocket ss = new ServerSocket(0)) {
            port = ss.getLocalPort();
        }
        roomAvailMap.put(10L, new AtomicInteger(2));
        roomAvailMap.put(20L, new AtomicInteger(2));

        RoomInventoryReader roomReader = (roomId, checkIn, checkOut) ->
                roomAvailMap.getOrDefault(roomId, new AtomicInteger(0)).get();
        TourDepartureInventoryReader tourReader = depId -> tourSlots.get();

        serverImpl = new RoomReservationRmiServiceImpl(
                roomReader, tourReader,
                "composite-node-" + port,
                RoomReservationRemote.BINDING_NAME,
                8_000L,
                5_000L
        );
        registry = LocateRegistry.createRegistry(port);
        registry.rebind(RoomReservationRemote.BINDING_NAME, serverImpl);
        clientStub = (RoomReservationRemote) LocateRegistry.getRegistry("127.0.0.1", port)
                .lookup(RoomReservationRemote.BINDING_NAME);
    }

    @AfterEach
    void tearDown() {
        if (serverImpl != null) {
            try {
                if (registry != null) {
                    registry.unbind(RoomReservationRemote.BINDING_NAME);
                }
            } catch (Exception ignored) {
            }
            try {
                UnicastRemoteObject.unexportObject(serverImpl, true);
            } catch (Exception ignored) {
            }
        }
    }

    @Test
    @DisplayName("Serialization round-trip cho CompositeTripReservationRequest và Result")
    void compositePayloadSerialization_preservesAllFields() throws Exception {
        LocalDate d1 = LocalDate.now().plusDays(10);
        CompositeTripReservationRequest req = new CompositeTripReservationRequest(
                77L, "DEP-DLNT-01", 2, 10,
                List.of(
                        new CompositeStayHoldItem(10L, "LATA Đà Lạt", d1, d1.plusDays(2), 1, 2),
                        new CompositeStayHoldItem(20L, "Vinpearl Nha Trang", d1.plusDays(2), d1.plusDays(3), 1, 2)
                ),
                "user@travelmate.vn", "TOUR", false
        );
        CompositeTripReservationRequest copy = roundTrip(req);
        assertThat(copy.getTourDepartureId()).isEqualTo(77L);
        assertThat(copy.getStayItems()).hasSize(2);
        assertThat(copy.getStayItems().get(1).getRoomName()).isEqualTo("Vinpearl Nha Trang");

        CompositeTripReservationResult res = CompositeTripReservationResult.soldOut(
                req.getRequestId(), 10, true, 2, "ROOM", 20L, "Hết phòng Nha Trang", "node-1");
        CompositeTripReservationResult resCopy = roundTrip(res);
        assertThat(resCopy.getFailedResourceType()).isEqualTo("ROOM");
        assertThat(resCopy.getFailedResourceId()).isEqualTo(20L);
    }

    @Test
    @DisplayName("Chặng 1 còn phòng nhưng Chặng 2 hết phòng -> hoàn trả toàn bộ lock, không ảnh hưởng khách sạn chặng 1")
    void partialSelloutOnSegment2_compensatesAndKeepsSegment1Unlocked() throws Exception {
        roomAvailMap.put(10L, new AtomicInteger(1)); // Chặng 1 còn 1 phòng
        roomAvailMap.put(20L, new AtomicInteger(0)); // Chặng 2 hết phòng!

        LocalDate d1 = LocalDate.now().plusDays(12);
        CompositeTripReservationRequest comboReq = new CompositeTripReservationRequest(
                88L, "DEP-DLNT-PARTIAL", 2, 10,
                List.of(
                        new CompositeStayHoldItem(20L, "Vinpearl Nha Trang", d1.plusDays(2), d1.plusDays(3), 1, 0),
                        new CompositeStayHoldItem(10L, "LATA Đà Lạt", d1, d1.plusDays(2), 1, 1) // cố tình truyền ngược thứ tự roomId
                ),
                "user@travelmate.vn", "TOUR", false
        );

        CompositeTripReservationResult comboRes = clientStub.acquireCompositeReservation(comboReq);
        assertThat(comboRes.isAllowedToProceed()).isFalse();
        assertThat(comboRes.getOutcome()).isEqualTo(RoomReservationOutcome.SOLD_OUT);
        assertThat(comboRes.getFailedResourceType()).isEqualTo("ROOM");
        assertThat(comboRes.getFailedResourceId()).isEqualTo(20L);

        // Chặng 1 (roomId=10) KHÔNG bị treo lock và vẫn có thể đặt phòng lẻ ngay lập tức!
        RoomReservationResult standaloneRes = clientStub.acquireReservation(new RoomReservationRequest(
                10L, "LATA Đà Lạt", "phòng", d1, d1.plusDays(2), 1,
                "single@travelmate.vn", "ONLINE", 1, false
        ));
        assertThat(standaloneRes.isAllowedToProceed()).isTrue();
        clientStub.releaseReservation(new RoomReservationReleaseRequest(
                standaloneRes.getReservationToken(), 10L, true, "BK-01"));
    }

    @Test
    @DisplayName("Tranh chấp đồng thời 2 suất tour cuối + tranh chấp giữa đặt phòng lẻ và Tour không deadlock")
    void concurrentTourAndSingleRoom_serializesWithoutDeadlock() throws Exception {
        tourSlots.set(2);
        roomAvailMap.put(10L, new AtomicInteger(2));
        roomAvailMap.put(20L, new AtomicInteger(2));

        LocalDate d1 = LocalDate.now().plusDays(14);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Future<CompositeTripReservationResult> f1 = pool.submit(() -> {
                ready.countDown();
                start.await();
                CompositeTripReservationResult r = clientStub.acquireCompositeReservation(
                        new CompositeTripReservationRequest(99L, "DEP-LAST2", 2, 2,
                                List.of(new CompositeStayHoldItem(10L, "LATA", d1, d1.plusDays(2), 1, 2)),
                                "u1@travelmate.vn", "COMBO", false));
                if (r.isAllowedToProceed()) {
                    tourSlots.addAndGet(-2);
                    roomAvailMap.get(10L).addAndGet(-1);
                    clientStub.releaseCompositeReservation(new CompositeTripReleaseRequest(
                            r.getCompositeReservationToken(), 99L, List.of(10L), true, "TRP-1"));
                }
                return r;
            });

            Future<CompositeTripReservationResult> f2 = pool.submit(() -> {
                ready.countDown();
                start.await();
                CompositeTripReservationResult r = clientStub.acquireCompositeReservation(
                        new CompositeTripReservationRequest(99L, "DEP-LAST2", 2, 2,
                                List.of(new CompositeStayHoldItem(10L, "LATA", d1, d1.plusDays(2), 1, 2)),
                                "u2@travelmate.vn", "COMBO", false));
                if (r.isAllowedToProceed()) {
                    tourSlots.addAndGet(-2);
                    roomAvailMap.get(10L).addAndGet(-1);
                    clientStub.releaseCompositeReservation(new CompositeTripReleaseRequest(
                            r.getCompositeReservationToken(), 99L, List.of(10L), true, "TRP-2"));
                }
                return r;
            });

            ready.await();
            start.countDown();

            CompositeTripReservationResult r1 = f1.get(10, TimeUnit.SECONDS);
            CompositeTripReservationResult r2 = f2.get(10, TimeUnit.SECONDS);

            assertThat(List.of(r1.getOutcome(), r2.getOutcome()))
                    .containsExactlyInAnyOrder(RoomReservationOutcome.PROCEED_TO_PAYMENT, RoomReservationOutcome.SOLD_OUT);
            assertThat(tourSlots.get()).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    @SuppressWarnings("unchecked")
    private <T extends Serializable> T roundTrip(T input) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(input);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return (T) ois.readObject();
        }
    }
}
