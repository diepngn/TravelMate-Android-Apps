package com.travelmate.rmi;

import java.io.IOException;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.rmi.server.RMIServerSocketFactory;
import java.util.Objects;

/**
 * Ràng buộc ServerSocket của Java RMI Registry và Remote Object chỉ lắng nghe đúng địa chỉ host cục bộ
 * (mặc định 127.0.0.1), tránh bind wildcard :: / 0.0.0.0 ra mạng ngoài hoặc Tailscale.
 */
final class LoopbackRmiServerSocketFactory implements RMIServerSocketFactory, Serializable {

    private static final long serialVersionUID = 1L;
    private static final int BACKLOG = 50;

    private final String bindHost;

    LoopbackRmiServerSocketFactory(String bindHost) {
        this.bindHost = (bindHost != null && !bindHost.isBlank()) ? bindHost.trim() : "127.0.0.1";
    }

    static boolean isLoopbackHost(String host) {
        if (host == null || host.isBlank()) {
            return true;
        }
        String normalized = host.trim();
        if ("127.0.0.1".equals(normalized)
                || "localhost".equalsIgnoreCase(normalized)
                || "::1".equals(normalized)
                || "[::1]".equals(normalized)) {
            return true;
        }
        try {
            return InetAddress.getByName(normalized).isLoopbackAddress();
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override
    public ServerSocket createServerSocket(int port) throws IOException {
        InetAddress addr = InetAddress.getByName(bindHost);
        return new ServerSocket(port, BACKLOG, addr);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof LoopbackRmiServerSocketFactory that)) {
            return false;
        }
        return Objects.equals(bindHost, that.bindHost);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bindHost);
    }
}
