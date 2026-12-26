package com.travelmate.rmi;

/**
 * Ngoại lệ nghiệp vụ khi khách hàng bị chặn do hết phòng hoặc thua tranh chấp phòng cuối qua RMI.
 */
public class RoomSoldOutException extends RuntimeException {

    public RoomSoldOutException(String message) {
        super(message);
    }
}
