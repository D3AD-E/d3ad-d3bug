package com.d3ad.deadd3bug.injector;

import java.io.File;
import java.net.URISyntaxException;
import java.util.List;

import com.sun.tools.attach.VirtualMachine;
import com.sun.tools.attach.VirtualMachineDescriptor;

public final class InjectorMain {
    private InjectorMain() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0) {
            printUsage();
            printJvmList();
            return;
        }

        String pid = args[0];
        File agentJar = args.length >= 2 ? new File(args[1]) : resolveAgentJarFromOwnDirectory();
        String options = args.length >= 3 ? args[2] : "";

        if (agentJar == null || !agentJar.isFile()) {
            throw new IllegalArgumentException("Agent jar not found. Pass it explicitly as the second argument.");
        }

        VirtualMachine virtualMachine = VirtualMachine.attach(pid);
        try {
            virtualMachine.loadAgent(agentJar.getAbsolutePath(), options);
        } finally {
            virtualMachine.detach();
        }

        System.out.println("Injected agent: " + agentJar.getAbsolutePath());
    }

    private static void printUsage() {
        System.out.println("Usage: java -jar deadd3bug-<version>-injector.jar <pid> [agent-jar] [agent-options]");
        System.out.println("If [agent-jar] is omitted, the injector looks for an *-agent.jar next to itself.");
        System.out.println();
    }

    private static void printJvmList() {
        List<VirtualMachineDescriptor> virtualMachines = VirtualMachine.list();
        if (virtualMachines.isEmpty()) {
            System.out.println("No attachable JVMs found.");
            return;
        }

        for (VirtualMachineDescriptor descriptor : virtualMachines) {
            System.out.println(descriptor.id() + " " + descriptor.displayName());
        }
    }

    private static File resolveAgentJarFromOwnDirectory() throws URISyntaxException {
        File self = new File(InjectorMain.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        File directory = self.isDirectory() ? self : self.getParentFile();
        if (directory == null || !directory.isDirectory()) {
            return null;
        }

        File[] matches = directory.listFiles();
        if (matches == null) {
            return null;
        }

        for (File candidate : matches) {
            if (candidate.isFile() && candidate.getName().endsWith("-agent.jar")) {
                return candidate;
            }
        }

        return null;
    }
}
