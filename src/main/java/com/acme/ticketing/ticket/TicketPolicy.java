package com.acme.ticketing.ticket;

public final class TicketPolicy {
    private TicketPolicy() {}

    public static boolean canTransition(Status from, Status to) {
        if (from == to) return false;
        return switch (from) {
            case OPEN -> to == Status.IN_PROGRESS || to == Status.CANCELLED;
            case IN_PROGRESS -> to == Status.OPEN || to == Status.BLOCKED
                    || to == Status.DONE || to == Status.CANCELLED;
            case BLOCKED -> to == Status.IN_PROGRESS || to == Status.CANCELLED;
            case DONE, CANCELLED -> false;
        };
    }
}
