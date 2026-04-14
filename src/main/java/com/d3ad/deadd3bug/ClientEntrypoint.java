package com.d3ad.deadd3bug;

public final class ClientEntrypoint {
    private static final ClientRuntime RUNTIME = new ClientRuntime();

    private ClientEntrypoint() {
    }

    public static void init() {
        RUNTIME.start();
    }

    public static ClientRuntime getRuntime() {
        return RUNTIME;
    }
}
