package com.travelmate.rmi;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * Giao diện Java RMI cho cơ chế tuần tự hóa và khóa giữ chỗ thời gian thực
 * (hỗ trợ cả đặt phòng đơn lẻ và đặt Tour + nhiều chặng phòng đồng bộ).
 */
public interface RoomReservationRemote extends Remote {

    String BINDING_NAME = "TravelMateRoomReservationService";

    RoomReservationResult acquireReservation(RoomReservationRequest request) throws RemoteException;

    boolean releaseReservation(RoomReservationReleaseRequest request) throws RemoteException;

    CompositeTripReservationResult acquireCompositeReservation(CompositeTripReservationRequest request) throws RemoteException;

    boolean releaseCompositeReservation(CompositeTripReleaseRequest request) throws RemoteException;

    RoomContentionStats getContentionStats() throws RemoteException;

    String ping() throws RemoteException;
}
