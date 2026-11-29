
package com.dsla.model;

public class LogEntry {

    private final String timestamp;
    private final String ipAddress;
    private final String username;
    private final String status;

    public LogEntry(String timestamp, String ipAddress,
                    String username, String status) {

        this.timestamp = timestamp;
        this.ipAddress = ipAddress;
        this.username = username;
        this.status = status;
    }

    public String getTimestamp() {
        return timestamp;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public String getUsername() {
        return username;
    }

    public String getStatus() {
        return status;
    }

    public boolean isFailedLogin() {
        return "FAILED".equalsIgnoreCase(status);
    }

    public boolean isSuccessfulLogin() {
        return "SUCCESS".equalsIgnoreCase(status);
    }

    @Override
    public String toString() {
        return timestamp + " | " + ipAddress
                + " | " + username + " | " + status;
    }
}
