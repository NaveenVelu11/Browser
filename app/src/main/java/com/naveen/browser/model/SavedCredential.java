package com.naveen.browser.model;

/**
 * Represents a saved login credential in the encrypted Password Manager.
 */
public class SavedCredential {
    private final String id;
    private final String originHost;
    private final String username;
    private final String password;
    private final long updatedAt;
    private boolean isCompromised;

    public SavedCredential(String id, String originHost, String username, String password, long updatedAt, boolean isCompromised) {
        this.id = id;
        this.originHost = originHost;
        this.username = username;
        this.password = password;
        this.updatedAt = updatedAt;
        this.isCompromised = isCompromised;
    }

    public String getId() { return id; }
    public String getOriginHost() { return originHost; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public long getUpdatedAt() { return updatedAt; }
    public boolean isCompromised() { return isCompromised; }
    public void setCompromised(boolean compromised) { isCompromised = compromised; }
}
