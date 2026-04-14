package com.d3ad.deadd3bug.agent;

import java.io.File;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.CodeSource;
import java.util.concurrent.atomic.AtomicBoolean;

public final class AgentBootstrap {
    private static final AtomicBoolean STARTED = new AtomicBoolean(false);

    private AgentBootstrap() {
    }

    public static void premain(String agentArgs, Instrumentation instrumentation) {
        bootstrap();
    }

    public static void agentmain(String agentArgs, Instrumentation instrumentation) {
        bootstrap();
    }

    private static void bootstrap() {
        if (!STARTED.compareAndSet(false, true)) {
            System.out.println("[D3AD D3BUG] Agent already started.");
            return;
        }

        Thread thread = new Thread(new Runnable() {
            @Override
            public void run() {
                waitForMinecraftAndStart();
            }
        }, "D3AD-D3BUG-Agent");
        thread.setDaemon(true);
        thread.start();
    }

    private static void waitForMinecraftAndStart() {
        while (true) {
            try {
                ClassLoader launchClassLoader = getLaunchClassLoader();
                if (launchClassLoader == null) {
                    sleep();
                    continue;
                }

                addAgentJarToLaunchLoader(launchClassLoader);

                Class<?> minecraftClass = Class.forName("net.minecraft.client.Minecraft", false, launchClassLoader);
                Object minecraft = minecraftClass.getMethod("getMinecraft").invoke(null);
                if (minecraft == null) {
                    sleep();
                    continue;
                }

                Thread.currentThread().setContextClassLoader(launchClassLoader);
                Class<?> entrypointClass = Class.forName("com.d3ad.deadd3bug.ClientEntrypoint", true, launchClassLoader);
                entrypointClass.getMethod("init").invoke(null);
                System.out.println("[D3AD D3BUG] Runtime initialized.");
                return;
            } catch (Throwable throwable) {
                throwable.printStackTrace();
                sleep();
            }
        }
    }

    private static ClassLoader getLaunchClassLoader() throws Exception {
        Class<?> launchClass = Class.forName("net.minecraft.launchwrapper.Launch");
        Field classLoaderField = launchClass.getDeclaredField("classLoader");
        classLoaderField.setAccessible(true);
        return (ClassLoader) classLoaderField.get(null);
    }

    private static void addAgentJarToLaunchLoader(ClassLoader launchClassLoader) throws Exception {
        URL agentJar = resolveAgentJarUrl();
        if (agentJar == null) {
            return;
        }

        if (launchClassLoader instanceof URLClassLoader) {
            URLClassLoader urlClassLoader = (URLClassLoader) launchClassLoader;
            for (URL existing : urlClassLoader.getURLs()) {
                if (sameFile(existing, agentJar)) {
                    return;
                }
            }
        }

        Method addUrl = findAddUrlMethod(launchClassLoader.getClass());
        if (addUrl == null) {
            throw new IllegalStateException("Could not find addURL(URL) on " + launchClassLoader.getClass().getName());
        }
        addUrl.setAccessible(true);
        addUrl.invoke(launchClassLoader, agentJar);
    }

    private static Method findAddUrlMethod(Class<?> type) {
        Class<?> current = type;
        while (current != null) {
            try {
                return current.getDeclaredMethod("addURL", URL.class);
            } catch (NoSuchMethodException ignored) {
                current = current.getSuperclass();
            }
        }
        return null;
    }

    private static URL resolveAgentJarUrl() throws Exception {
        CodeSource codeSource = AgentBootstrap.class.getProtectionDomain().getCodeSource();
        if (codeSource == null) {
            return null;
        }

        URL location = codeSource.getLocation();
        if (location == null) {
            return null;
        }

        File file = new File(location.toURI());
        return file.toURI().toURL();
    }

    private static boolean sameFile(URL left, URL right) {
        try {
            return new File(left.toURI()).equals(new File(right.toURI()));
        } catch (Exception ignored) {
            return left.toExternalForm().equals(right.toExternalForm());
        }
    }

    private static void sleep() {
        try {
            Thread.sleep(1000L);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
        }
    }
}
