package travel_plan.api_gateway.model;

public enum Privilege {

    // Users
    USER_READ_ALL,
    USER_CREATE,
    USER_UPDATE,
    USER_DELETE,

    // Role change requests
    ROLE_CHANGE_REQUEST_CREATE,
    ROLE_CHANGE_REQUEST_READ,
    ROLE_CHANGE_REQUEST_READ_OWN,
    ROLE_CHANGE_REQUEST_REVIEW,

    // Travels
    TRAVEL_CREATE,
    TRAVEL_READ,
    TRAVEL_UPDATE,
    TRAVEL_DELETE,

    // Subscriptions
    SUBSCRIPTION_CREATE,
    SUBSCRIPTION_READ,
    SUBSCRIPTION_DELETE,

    // Payments
    PAYMENT_CREATE,
    PAYMENT_READ,

    // Payment gateway configuration
    PAYMENT_GATEWAY_CREATE,
    PAYMENT_GATEWAY_READ,
    PAYMENT_GATEWAY_UPDATE,
    PAYMENT_GATEWAY_DELETE,

    // Feedback
    FEEDBACK_CREATE,
    FEEDBACK_READ,
    FEEDBACK_DELETE,

    // Reports
    REPORT_CREATE,
    REPORT_READ,
    REPORT_READ_OWN,
    REPORT_UPDATE,
    REPORT_READ_MANAGER_COUNT,

    // Analytics
    ANALYTICS_READ,

    // Manager dashboard
    MANAGER_DASHBOARD_READ,
    MANAGER_TRAVELERS_READ,
    MANAGER_PUBLIC_PAGE_READ,

    // Recommendations
    RECOMMENDATION_READ
}
