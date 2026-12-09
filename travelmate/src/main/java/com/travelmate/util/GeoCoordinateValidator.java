package com.travelmate.util;

/**
 * Tiện ích kiểm tra hợp lệ tọa độ địa lý WGS84 dùng chung cho lưu trú, điểm hẹn tour và dẫn đường AR.
 */
public final class GeoCoordinateValidator {

    private GeoCoordinateValidator() {
    }

    public static boolean isFiniteCoordinate(Double latitude, Double longitude) {
        if (latitude == null || longitude == null) {
            return false;
        }
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) {
            return false;
        }
        if (latitude < -90.0 || latitude > 90.0 || longitude < -180.0 || longitude > 180.0) {
            return false;
        }
        return !(Math.abs(latitude) < 1e-7 && Math.abs(longitude) < 1e-7);
    }

    public static void validatePairOrBothNull(Double latitude, Double longitude, String label) {
        if (latitude == null && longitude == null) {
            return;
        }
        if (latitude == null || longitude == null) {
            throw new IllegalArgumentException(label + " phải nhập đầy đủ cả vĩ độ và kinh độ.");
        }
        if (!Double.isFinite(latitude) || latitude < -90.0 || latitude > 90.0) {
            throw new IllegalArgumentException(label + ": vĩ độ phải nằm trong khoảng [-90, 90].");
        }
        if (!Double.isFinite(longitude) || longitude < -180.0 || longitude > 180.0) {
            throw new IllegalArgumentException(label + ": kinh độ phải nằm trong khoảng [-180, 180].");
        }
        if (Math.abs(latitude) < 1e-7 && Math.abs(longitude) < 1e-7) {
            throw new IllegalArgumentException(label + " không được là tọa độ (0, 0).");
        }
    }

    public static void validateRequiredCoordinate(Double latitude, Double longitude, String label) {
        validatePairOrBothNull(latitude, longitude, label);
        if (!isFiniteCoordinate(latitude, longitude)) {
            throw new IllegalArgumentException(label + " không được để trống.");
        }
    }
}
