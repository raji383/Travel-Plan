package travel_plan.travel.model.enums;

public enum TravelStatus { DRAFT, PUBLISHED, ARCHIVED , CANCELLED;




      public boolean canMoveTo(TravelStatus next) {
        return switch (this) {
            case DRAFT -> next == PUBLISHED || next == CANCELLED;
            case PUBLISHED -> next == ARCHIVED || next == CANCELLED;
            case ARCHIVED -> next == CANCELLED;
            default -> false;
        };
    }
     public boolean isFinal() {
        return this == ARCHIVED || this == CANCELLED;
    }

 }
