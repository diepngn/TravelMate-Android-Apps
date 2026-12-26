package com.travelmate.rmi;

import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.RMIServerSocketFactory;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;

/**
 * Entry point độc lập để khởi chạy Java RMI Server riêng ngoài Spring Boot nếu cần demo 2 tiến trình tách biệt.
 *
 * Cấu hình qua biến môi trường:
 *   TRAVELMATE_RMI_HOST (mặc định 127.0.0.1)
 *   TRAVELMATE_RMI_PORT (mặc định 1099)
 *   DB_URL, DB_USERNAME, DB_PASSWORD (kết nối MySQL travelmate_db để đọc tồn kho phòng trực tiếp)
 */
public class RoomReservationRmiServerMain {

    public static void main(String[] args) throws Exception {
        String host = envOrDefault("TRAVELMATE_RMI_HOST", "127.0.0.1");
        int port = Integer.parseInt(envOrDefault("TRAVELMATE_RMI_PORT", "1099"));
        int objectPort = Integer.parseInt(envOrDefault("TRAVELMATE_RMI_OBJECT_PORT", "1098"));
        String dbUrl = envOrDefault("DB_URL",
                "jdbc:mysql://localhost:3306/travelmate_db?useSSL=false&serverTimezone=Asia/Ho_Chi_Minh&allowPublicKeyRetrieval=true");
        String dbUser = envOrDefault("DB_USERNAME", "root");
        String dbPass = envOrDefault("DB_PASSWORD", "root");

        System.setProperty("java.rmi.server.hostname", host);

        RoomInventoryReader jdbcInventoryReader = (roomId, checkIn, checkOut) ->
                queryAvailableRoomsViaJdbc(dbUrl, dbUser, dbPass, roomId, checkIn, checkOut);

        RMIServerSocketFactory serverSocketFactory = LoopbackRmiServerSocketFactory.isLoopbackHost(host)
                ? new LoopbackRmiServerSocketFactory(host)
                : null;
        Registry registry = serverSocketFactory != null
                ? LocateRegistry.createRegistry(port, null, serverSocketFactory)
                : LocateRegistry.createRegistry(port);
        RoomReservationRmiServiceImpl remoteService = new RoomReservationRmiServiceImpl(
                jdbcInventoryReader,
                null,
                "travelmate-standalone-rmi-" + port,
                RoomReservationRemote.BINDING_NAME,
                15_000L,
                10_000L,
                objectPort,
                serverSocketFactory
        );
        registry.rebind(RoomReservationRemote.BINDING_NAME, remoteService);

        System.out.printf("TravelMate Standalone RMI Server running at rmi://%s:%d/%s%n",
                host, port, RoomReservationRemote.BINDING_NAME);

        new CountDownLatch(1).await();
    }

    private static int queryAvailableRoomsViaJdbc(String dbUrl,
                                                  String dbUser,
                                                  String dbPass,
                                                  Long roomId,
                                                  LocalDate checkIn,
                                                  LocalDate checkOut) {
        String roomSql = "SELECT available_quantity FROM rooms WHERE id = ?";
        String activeSql = "SELECT COALESCE(SUM(room_quantity), 0) FROM bookings WHERE room_id = ? " +
                "AND booking_status IN ('PENDING_PAYMENT','PENDING_ADMIN_APPROVAL','CONFIRMED','CHECKED_IN')";
        String overlapSql = "SELECT COALESCE(SUM(room_quantity), 0) FROM bookings WHERE room_id = ? " +
                "AND booking_status IN ('PENDING_PAYMENT','PENDING_ADMIN_APPROVAL','CONFIRMED','CHECKED_IN') " +
                "AND check_in < ? AND check_out > ?";
        try (Connection conn = DriverManager.getConnection(dbUrl, dbUser, dbPass)) {
            int availableQty = 0;
            try (PreparedStatement ps = conn.prepareStatement(roomSql)) {
                ps.setLong(1, roomId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        return 0;
                    }
                    availableQty = rs.getInt(1);
                }
            }
            int activeSum = 0;
            try (PreparedStatement ps = conn.prepareStatement(activeSql)) {
                ps.setLong(1, roomId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        activeSum = rs.getInt(1);
                    }
                }
            }
            int overlapSum = 0;
            try (PreparedStatement ps = conn.prepareStatement(overlapSql)) {
                ps.setLong(1, roomId);
                ps.setObject(2, checkOut);
                ps.setObject(3, checkIn);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        overlapSum = rs.getInt(1);
                    }
                }
            }
            int total = availableQty + activeSum;
            return Math.max(0, total - overlapSum);
        } catch (Exception e) {
            throw new IllegalStateException("Standalone RMI JDBC query failed: " + e.getMessage(), e);
        }
    }

    private static String envOrDefault(String name, String defaultVal) {
        String val = System.getenv(name);
        return (val != null && !val.isBlank()) ? val.trim() : defaultVal;
    }
}
