package com.travelmate.rmi;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.ServerSocket;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Java RMI Server + Serialization — Chặn tranh chấp đặt phòng cuối")
class RoomReservationRmiSerializationTest {

    private int port;
    private Registry registry;
    private RoomReservationRmiServiceImpl serverImpl;
    private final AtomicInteger simulatedAvailableRooms = new AtomicInteger(1);

    @BeforeEach
    void setUp() throws Exception {
        System.setProperty("java.rmi.server.hostname", "127.0.0.1");
        try (ServerSocket ss = new ServerSocket(0)) {
            port = ss.getLocalPort();
        }
        RoomInventoryReader reader = (roomId, checkIn, checkOut) -> simulatedAvailableRooms.get();
        serverImpl = new RoomReservationRmiServiceImpl(
                reader,
                "test-rmi-node-" + port,
                RoomReservationRemote.BINDING_NAME,
                10_000L,
                5_000L
        );
        registry = LocateRegistry.createRegistry(port);
        registry.rebind(RoomReservationRemote.BINDING_NAME, serverImpl);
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
    @DisplayName("Java Serialization round-trip cho tất cả payload RMI")
    void serializationRoundTrip_preservesAllFields() throws Exception {
        LocalDate checkIn = LocalDate.now().plusDays(5);
        LocalDate checkOut = LocalDate.now().plusDays(7);

        RoomReservationRequest request = new RoomReservationRequest(
                99L, "Deluxe Cuối Cùng", "phòng", checkIn, checkOut,
                1, "khach1@travelmate.vn", "ONLINE", 1, false);
        RoomReservationRequest reqCopy = roundTrip(request);
        assertThat(reqCopy.getRequestId()).isEqualTo(request.getRequestId());
        assertThat(reqCopy.getRoomId()).isEqualTo(99L);
        assertThat(reqCopy.getCheckIn()).isEqualTo(checkIn);
        assertThat(reqCopy.getCheckOut()).isEqualTo(checkOut);
        assertThat(reqCopy.getRequestedQuantity()).isEqualTo(1);

        RoomReservationResult result = RoomReservationResult.soldOut(
                request.getRequestId(), 99L, 0, true, 2,
                "⚠️ Đã hết phòng!", "node-1");
        RoomReservationResult resCopy = roundTrip(result);
        assertThat(resCopy.getOutcome()).isEqualTo(RoomReservationOutcome.SOLD_OUT);
        assertThat(resCopy.isAllowedToProceed()).isFalse();
        assertThat(resCopy.isContentionDetected()).isTrue();
        assertThat(resCopy.getMessage()).contains("Đã hết phòng");
    }

    @Test
    @DisplayName("Tranh chấp 1 phòng cuối giữa 2 khách: 1 được bước tiếp thanh toán, 1 nhận Đã hết phòng")
    void concurrentTwoUsersLastRoom_oneProceedsAndOneGetsSoldOut() throws Exception {
        simulatedAvailableRooms.set(1);
        RoomReservationRemote stub = (RoomReservationRemote)
                LocateRegistry.getRegistry("127.0.0.1", port).lookup(RoomReservationRemote.BINDING_NAME);

        assertThat(stub.ping()).contains("PONG:test-rmi-node-");

        LocalDate checkIn = LocalDate.now().plusDays(10);
        LocalDate checkOut = LocalDate.now().plusDays(12);

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);

        try {
            Callable<RoomReservationResult> taskA = () -> attemptBooking(stub, "khachA@travelmate.vn", checkIn, checkOut, ready, go);
            Callable<RoomReservationResult> taskB = () -> attemptBooking(stub, "khachB@travelmate.vn", checkIn, checkOut, ready, go);

            Future<RoomReservationResult> fA = pool.submit(taskA);
            Future<RoomReservationResult> fB = pool.submit(taskB);

            ready.await();
            go.countDown();

            List<RoomReservationResult> results = List.of(fA.get(), fB.get());

            long winners = results.stream()
                    .filter(r -> r.getOutcome() == RoomReservationOutcome.PROCEED_TO_PAYMENT && r.isAllowedToProceed())
                    .count();
            long losers = results.stream()
                    .filter(r -> r.getOutcome() == RoomReservationOutcome.SOLD_OUT && !r.isAllowedToProceed())
                    .count();

            assertThat(winners).isEqualTo(1);
            assertThat(losers).isEqualTo(1);
            assertThat(simulatedAvailableRooms.get()).isZero();

            RoomReservationResult loser = results.stream()
                    .filter(r -> r.getOutcome() == RoomReservationOutcome.SOLD_OUT)
                    .findFirst().orElseThrow();
            assertThat(loser.getMessage()).contains("Đã hết phòng");

            RoomContentionStats stats = stub.getContentionStats();
            assertThat(stats.getTotalRequests()).isEqualTo(2);
            assertThat(stats.getTotalProceedToPayment()).isEqualTo(1);
            assertThat(stats.getTotalSoldOutBlocked()).isEqualTo(1);
            assertThat(stats.getActiveLeases()).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Tranh chấp 1 phòng cuối giữa 5 khách đồng thời: đúng 1 khách thắng, 4 khách hết phòng")
    void concurrentFiveUsersLastRoom_onlyOneProceedsAndFourSoldOut() throws Exception {
        simulatedAvailableRooms.set(1);
        RoomReservationRemote stub = (RoomReservationRemote)
                LocateRegistry.getRegistry("127.0.0.1", port).lookup(RoomReservationRemote.BINDING_NAME);

        LocalDate checkIn = LocalDate.now().plusDays(15);
        LocalDate checkOut = LocalDate.now().plusDays(17);

        int clients = 5;
        CountDownLatch ready = new CountDownLatch(clients);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(clients);

        try {
            List<Future<RoomReservationResult>> futures = new ArrayList<>();
            for (int i = 1; i <= clients; i++) {
                String email = "khach" + i + "@travelmate.vn";
                futures.add(pool.submit(() -> attemptBooking(stub, email, checkIn, checkOut, ready, go)));
            }

            ready.await();
            go.countDown();

            List<RoomReservationResult> results = new ArrayList<>();
            for (Future<RoomReservationResult> f : futures) {
                results.add(f.get());
            }

            assertThat(results).hasSize(5);
            assertThat(results.stream().filter(r -> r.getOutcome() == RoomReservationOutcome.PROCEED_TO_PAYMENT)).hasSize(1);
            assertThat(results.stream().filter(r -> r.getOutcome() == RoomReservationOutcome.SOLD_OUT)).hasSize(4);
            assertThat(simulatedAvailableRooms.get()).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    @Test
    @DisplayName("Còn 2 phòng, 3 khách đặt cùng lúc mỗi người 1 phòng: 2 khách thanh toán, khách thứ 3 hết phòng")
    void concurrentThreeUsersTwoRooms_twoProceedOneSoldOut() throws Exception {
        simulatedAvailableRooms.set(2);
        RoomReservationRemote stub = (RoomReservationRemote)
                LocateRegistry.getRegistry("127.0.0.1", port).lookup(RoomReservationRemote.BINDING_NAME);

        LocalDate checkIn = LocalDate.now().plusDays(20);
        LocalDate checkOut = LocalDate.now().plusDays(22);

        CountDownLatch ready = new CountDownLatch(3);
        CountDownLatch go = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(3);

        try {
            List<Future<RoomReservationResult>> futures = new ArrayList<>();
            for (int i = 1; i <= 3; i++) {
                String email = "guest" + i + "@travelmate.vn";
                futures.add(pool.submit(() -> attemptBooking(stub, email, checkIn, checkOut, ready, go)));
            }

            ready.await();
            go.countDown();

            List<RoomReservationResult> results = new ArrayList<>();
            for (Future<RoomReservationResult> f : futures) {
                results.add(f.get());
            }

            assertThat(results.stream().filter(r -> r.getOutcome() == RoomReservationOutcome.PROCEED_TO_PAYMENT)).hasSize(2);
            assertThat(results.stream().filter(r -> r.getOutcome() == RoomReservationOutcome.SOLD_OUT)).hasSize(1);
            assertThat(simulatedAvailableRooms.get()).isZero();
        } finally {
            pool.shutdownNow();
        }
    }

    private RoomReservationResult attemptBooking(RoomReservationRemote stub,
                                                 String email,
                                                 LocalDate checkIn,
                                                 LocalDate checkOut,
                                                 CountDownLatch ready,
                                                 CountDownLatch go) throws Exception {
        ready.countDown();
        go.await();

        RoomReservationRequest req = new RoomReservationRequest(
                101L, "Ocean Suite", "phòng", checkIn, checkOut,
                1, email, "ONLINE", null, false);
        RoomReservationResult res = stub.acquireReservation(req);
        if (res.isAllowedToProceed()) {
            boolean committed = false;
            try {
                // Mô phỏng thời gian ghi MySQL (60ms) để khách còn lại chắc chắn tạo tranh chấp tại cổng RMI
                Thread.sleep(60);
                simulatedAvailableRooms.decrementAndGet();
                committed = true;
            } finally {
                stub.releaseReservation(new RoomReservationReleaseRequest(
                        res.getReservationToken(), 101L, committed, "BK-TEST"));
            }
        }
        return res;
    }

    @SuppressWarnings("unchecked")
    private static <T> T roundTrip(T obj) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(obj);
        }
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(baos.toByteArray()))) {
            return (T) ois.readObject();
        }
    }
}
