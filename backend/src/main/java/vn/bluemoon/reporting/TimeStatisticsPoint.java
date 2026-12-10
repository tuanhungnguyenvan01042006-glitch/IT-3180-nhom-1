package vn.bluemoon.reporting;

public record TimeStatisticsPoint(
        String bucket,
        String amountDue,
        long obligations,
        String amountCollected,
        long payments) {}
