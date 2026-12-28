package travel_plan.travel.model.enums;

public enum TravelStatus {

    DRAFT,
    PUBLISHED,
    ARCHIVED,
    CANCELLED;

    public boolean canMoveTo(TravelStatus next) {

        if (next == null || this == next) {
            return false;
        }

        return switch (this) {
            case DRAFT ->
                    next == PUBLISHED || next == CANCELLED;

            case PUBLISHED ->
                    next == ARCHIVED || next == CANCELLED;

            case ARCHIVED ->
                    next == CANCELLED;

            case CANCELLED ->
                    false;
        };
    }

    public boolean isFinal() {
        return this == ARCHIVED || this == CANCELLED;
    }
}
