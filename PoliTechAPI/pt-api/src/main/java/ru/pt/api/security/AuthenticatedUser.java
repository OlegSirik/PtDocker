package ru.pt.api.security;

/**
 * Interface representing an authenticated user's context.
 * Used across all modules without dependency on pt-auth implementation.
 * 
 * Principal (accountId) — WHO
 * Acting account — WHERE (root of access tree)
 * Permission — WHAT
 * Resource — ON WHAT
 */
public interface AuthenticatedUser {
    
    /**
     * Get the unique identifier of the user's account login record
     */
    Long getId();
    
    /**
     * Get the username (login)
     */
    String getUsername();
    
    // ===== Tenant context =====
    
    /**
     * Get the tenant code (e.g., "VSK", "PT")
     */
    String getTenantCode();
    
    /**
     * Get the tenant ID
     */
    Long getTenantId();
    
    // ===== Account context =====
    
    /**
     * Get the account ID (leaf node in hierarchy)
     */
    Long getAccountId();
    
    /**
     * Get the account name
     */
    String getAccountName();
    
    /**
     * Get the acting account ID (root of access tree, may differ from accountId)
     */
    Long getActingAccountId();
    
    // ===== Client context =====
    
    /**
     * Get the client ID
     */
    Long getClientId();
    
    /**
     * Get the client name
     */
    String getClientName();
    
    // ===== Roles & permissions =====
    
    /**
     * Get the user's primary role (e.g., "CLIENT_ADMIN", "GROUP_ADMIN")
     */
    String getUserRole();
    
    /**
     * Check if user is the default account for this login
     */
    boolean isDefault();

    String getAccountPath();

    String getDataScope();
}
