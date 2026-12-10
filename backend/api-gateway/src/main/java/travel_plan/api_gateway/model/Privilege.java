package travel_plan.api_gateway.model;

public enum Privilege {
    // User Privileges
    USER_READ_ALL,
    USER_CREATE,
    USER_UPDATE,
    USER_DELETE,

    // Payment Privileges
    PAYMENT_GATEWAY_READ,
    PAYMENT_GATEWAY_CREATE,
    PAYMENT_GATEWAY_UPDATE,
    PAYMENT_GATEWAY_DELETE,

    // travel
    TRAVEL_CREATE,
    TRAVEL_READ,
    TRAVEL_DELETE,
    TRAVEL_UPDATE
}