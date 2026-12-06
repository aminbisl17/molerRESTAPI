package com.example.moler.configuration;

public class TenantContext {

    private static final ThreadLocal<String> CURRENT_TENANT =
            new ThreadLocal<>();

    private static final ThreadLocal<Long> CURRENT_TENANT_ID =
            new ThreadLocal<>();

    private static final ThreadLocal<String> CURRENT_TENANT_KEY =
            new ThreadLocal<>();

    // dbo.tenants.name (company name)
    private static final ThreadLocal<String> CURRENT_TENANT_NAME =
            new ThreadLocal<>();

    // Company tax flags from dbo.companyauth (false when not set)
    private static final ThreadLocal<Boolean> TVSH_ENABLED =
            new ThreadLocal<>();

    private static final ThreadLocal<Boolean> PAYROLL_ENABLED =
            new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTvshEnabled(boolean enabled) {
        TVSH_ENABLED.set(enabled);
    }

    /** Company charges VAT (TVSH) on services. */
    public static boolean isTvshEnabled() {
        return Boolean.TRUE.equals(TVSH_ENABLED.get());
    }

    public static void setPayrollEnabled(boolean enabled) {
        PAYROLL_ENABLED.set(enabled);
    }

    /** Company withholds pension and TAP from wages. */
    public static boolean isPayrollEnabled() {
        return Boolean.TRUE.equals(PAYROLL_ENABLED.get());
    }

    public static void setTenant(String tenant) {
        CURRENT_TENANT.set(tenant);
    }

    public static String getTenant() {
        return CURRENT_TENANT.get();
    }

    public static void setTenantId(Long tenantId) {
        CURRENT_TENANT_ID.set(tenantId);
    }

    public static Long getTenantId() {
        return CURRENT_TENANT_ID.get();
    }

    public static void setTenantKey(String tenantKey) {
        CURRENT_TENANT_KEY.set(tenantKey);
    }

    public static String getTenantKey() {
        return CURRENT_TENANT_KEY.get();
    }

    public static void setTenantName(String tenantName) {
        CURRENT_TENANT_NAME.set(tenantName);
    }

    public static String getTenantName() {
        return CURRENT_TENANT_NAME.get();
    }

    public static void clear() {
        CURRENT_TENANT_NAME.remove();
        CURRENT_TENANT.remove();
        CURRENT_TENANT_ID.remove();
        CURRENT_TENANT_KEY.remove();
        TVSH_ENABLED.remove();
        PAYROLL_ENABLED.remove();
    }
}