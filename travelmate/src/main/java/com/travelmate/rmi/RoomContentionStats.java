package com.travelmate.rmi;

import java.io.Serializable;
import java.util.List;

/**
 * Thống kê hoạt động của RMI Server + Java Serialization khi xử lý tranh chấp đặt phòng.
 */
public final class RoomContentionStats implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String rmiServerNode;
    private final String bindingName;
    private final long totalRequests;
    private final long totalProceedToPayment;
    private final long totalSoldOutBlocked;
    private final long totalContentionConflicts;
    private final int activeLeases;
    private final List<RoomContentionEvent> recentEvents;

    public RoomContentionStats(String rmiServerNode,
                               String bindingName,
                               long totalRequests,
                               long totalProceedToPayment,
                               long totalSoldOutBlocked,
                               long totalContentionConflicts,
                               int activeLeases,
                               List<RoomContentionEvent> recentEvents) {
        this.rmiServerNode = rmiServerNode;
        this.bindingName = bindingName;
        this.totalRequests = totalRequests;
        this.totalProceedToPayment = totalProceedToPayment;
        this.totalSoldOutBlocked = totalSoldOutBlocked;
        this.totalContentionConflicts = totalContentionConflicts;
        this.activeLeases = activeLeases;
        this.recentEvents = recentEvents != null ? List.copyOf(recentEvents) : List.of();
    }

    public String getRmiServerNode() {
        return rmiServerNode;
    }

    public String getBindingName() {
        return bindingName;
    }

    public long getTotalRequests() {
        return totalRequests;
    }

    public long getTotalProceedToPayment() {
        return totalProceedToPayment;
    }

    public long getTotalSoldOutBlocked() {
        return totalSoldOutBlocked;
    }

    public long getTotalContentionConflicts() {
        return totalContentionConflicts;
    }

    public int getActiveLeases() {
        return activeLeases;
    }

    public List<RoomContentionEvent> getRecentEvents() {
        return recentEvents;
    }
}
