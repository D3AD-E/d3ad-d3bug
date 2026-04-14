"use strict";

const watchMode = __WATCH_MODE__;
const refreshDelayMs = 1000;
const candidateClassNames = [
    "net.minecraft.client.Minecraft",
    "net.minecraft.client.main.Main",
    "net.minecraft.launchwrapper.Launch",
    "cpw.mods.fml.common.Loader",
    "cpw.mods.fml.common.FMLCommonHandler"
];

let env = null;
const seenLoaderDescriptions = {};
const seenLoaderHits = {};

function log(message) {
    console.log("[D3AD D3BUG][Frida][Inspect] " + message);
}

function getJvmExport(name) {
    const module = Process.findModuleByName("jvm.dll");
    if (module === null) {
        throw new Error("jvm.dll is not loaded in the target process.");
    }

    const address = module.getExportByName(name);
    if (address === null) {
        throw new Error(name + " was not found in jvm.dll.");
    }
    return address;
}

const JNI_GetCreatedJavaVMs = new NativeFunction(
    getJvmExport("JNI_GetCreatedJavaVMs"),
    "int",
    ["pointer", "int", "pointer"]
);

function tableFunction(basePtr, index, returnType, argumentTypes) {
    const table = basePtr.readPointer();
    const fn = table.add(index * Process.pointerSize).readPointer();
    return new NativeFunction(fn, returnType, argumentTypes);
}

function getJavaVm() {
    const vmBuffer = Memory.alloc(Process.pointerSize);
    const countBuffer = Memory.alloc(4);
    countBuffer.writeU32(0);

    const status = JNI_GetCreatedJavaVMs(vmBuffer, 1, countBuffer);
    if (status !== 0) {
        throw new Error("JNI_GetCreatedJavaVMs failed with status " + status);
    }

    if (countBuffer.readU32() < 1) {
        throw new Error("No running Java VM was found.");
    }

    return vmBuffer.readPointer();
}

const javaVm = getJavaVm();
const AttachCurrentThread = tableFunction(javaVm, 4, "int", ["pointer", "pointer", "pointer"]);

function getEnv() {
    if (env !== null) {
        return env;
    }

    const envBuffer = Memory.alloc(Process.pointerSize);
    const status = AttachCurrentThread(javaVm, envBuffer, NULL);
    if (status !== 0) {
        throw new Error("AttachCurrentThread failed with status " + status);
    }

    env = envBuffer.readPointer();
    return env;
}

function envFunction(index, returnType, argumentTypes) {
    return tableFunction(getEnv(), index, returnType, argumentTypes);
}

const FindClass = envFunction(6, "pointer", ["pointer", "pointer"]);
const ExceptionOccurred = envFunction(15, "pointer", ["pointer"]);
const ExceptionDescribe = envFunction(16, "void", ["pointer"]);
const ExceptionClear = envFunction(17, "void", ["pointer"]);
const DeleteLocalRef = envFunction(23, "void", ["pointer", "pointer"]);
const NewObjectA = envFunction(30, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const GetObjectClass = envFunction(31, "pointer", ["pointer", "pointer"]);
const GetMethodID = envFunction(33, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallObjectMethodA = envFunction(36, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallVoidMethodA = envFunction(63, "void", ["pointer", "pointer", "pointer", "pointer"]);
const GetStaticMethodID = envFunction(113, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallStaticObjectMethodA = envFunction(116, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallStaticVoidMethodA = envFunction(143, "void", ["pointer", "pointer", "pointer", "pointer"]);
const NewStringUTF = envFunction(167, "pointer", ["pointer", "pointer"]);
const GetStringUTFChars = envFunction(169, "pointer", ["pointer", "pointer", "pointer"]);
const ReleaseStringUTFChars = envFunction(170, "void", ["pointer", "pointer", "pointer"]);
const GetArrayLength = envFunction(171, "int", ["pointer", "pointer"]);
const GetObjectArrayElement = envFunction(173, "pointer", ["pointer", "pointer", "int"]);

function checkException(stage) {
    const throwable = ExceptionOccurred(getEnv());
    if (!throwable.isNull()) {
        log("Java exception during " + stage);
        ExceptionDescribe(getEnv());
        ExceptionClear(getEnv());
        throw new Error("Java exception during " + stage);
    }
}

function javaClass(name) {
    const clazz = FindClass(getEnv(), Memory.allocUtf8String(name));
    checkException("FindClass(" + name + ")");
    if (clazz.isNull()) {
        throw new Error("Class not found: " + name);
    }
    return clazz;
}

function javaString(text) {
    const value = NewStringUTF(getEnv(), Memory.allocUtf8String(text));
    checkException("NewStringUTF");
    return value;
}

function toJsString(javaStringValue) {
    if (javaStringValue === null || javaStringValue.isNull()) {
        return null;
    }

    const chars = GetStringUTFChars(getEnv(), javaStringValue, NULL);
    checkException("GetStringUTFChars");
    const output = chars.readUtf8String();
    ReleaseStringUTFChars(getEnv(), javaStringValue, chars);
    return output;
}

function jvalueArray(values) {
    if (!values || values.length === 0) {
        return NULL;
    }

    const buffer = Memory.alloc(values.length * 8);
    for (let i = 0; i < values.length; i++) {
        buffer.add(i * 8).writePointer(values[i] || NULL);
    }
    return buffer;
}

function newObject(clazz, signature, values) {
    const ctor = GetMethodID(getEnv(), clazz, Memory.allocUtf8String("<init>"), Memory.allocUtf8String(signature));
    checkException("GetMethodID(<init>)");
    if (ctor.isNull()) {
        throw new Error("Constructor not found for signature " + signature);
    }

    const object = NewObjectA(getEnv(), clazz, ctor, jvalueArray(values));
    checkException("NewObjectA");
    return object;
}

function callObject(instance, ownerClass, name, signature, values) {
    const method = GetMethodID(getEnv(), ownerClass, Memory.allocUtf8String(name), Memory.allocUtf8String(signature));
    checkException("GetMethodID(" + name + ")");
    if (method.isNull()) {
        throw new Error("Method not found: " + name + " " + signature);
    }

    const result = CallObjectMethodA(getEnv(), instance, method, jvalueArray(values));
    checkException("CallObjectMethodA(" + name + ")");
    return result;
}

function tryCallObject(instance, ownerClass, name, signature, values) {
    const method = GetMethodID(getEnv(), ownerClass, Memory.allocUtf8String(name), Memory.allocUtf8String(signature));
    checkException("GetMethodID(" + name + ")");
    if (method.isNull()) {
        throw new Error("Method not found: " + name + " " + signature);
    }

    const result = CallObjectMethodA(getEnv(), instance, method, jvalueArray(values));
    const throwable = ExceptionOccurred(getEnv());
    if (!throwable.isNull()) {
        ExceptionClear(getEnv());
        DeleteLocalRef(getEnv(), throwable);
        return null;
    }
    return result;
}

function callStaticObject(ownerClass, name, signature, values) {
    const method = GetStaticMethodID(getEnv(), ownerClass, Memory.allocUtf8String(name), Memory.allocUtf8String(signature));
    checkException("GetStaticMethodID(" + name + ")");
    if (method.isNull()) {
        throw new Error("Static method not found: " + name + " " + signature);
    }

    const result = CallStaticObjectMethodA(getEnv(), ownerClass, method, jvalueArray(values));
    checkException("CallStaticObjectMethodA(" + name + ")");
    return result;
}

function callStaticVoid(ownerClass, name, signature, values) {
    const method = GetStaticMethodID(getEnv(), ownerClass, Memory.allocUtf8String(name), Memory.allocUtf8String(signature));
    checkException("GetStaticMethodID(" + name + ")");
    if (method.isNull()) {
        throw new Error("Static method not found: " + name + " " + signature);
    }

    CallStaticVoidMethodA(getEnv(), ownerClass, method, jvalueArray(values));
    checkException("CallStaticVoidMethodA(" + name + ")");
}

function objectClassName(objectRef) {
    if (objectRef === null || objectRef.isNull()) {
        return "null";
    }

    const classClass = javaClass("java/lang/Class");
    const objectClass = GetObjectClass(getEnv(), objectRef);
    checkException("GetObjectClass");
    const classNameRef = callObject(objectClass, classClass, "getName", "()Ljava/lang/String;", []);
    const result = toJsString(classNameRef) || "<unknown>";
    DeleteLocalRef(getEnv(), classNameRef);
    DeleteLocalRef(getEnv(), objectClass);
    DeleteLocalRef(getEnv(), classClass);
    return result;
}

function objectToString(objectRef) {
    if (objectRef === null || objectRef.isNull()) {
        return "null";
    }

    const objectClass = javaClass("java/lang/Object");
    const textRef = callObject(objectRef, objectClass, "toString", "()Ljava/lang/String;", []);
    const result = toJsString(textRef) || "<null>";
    DeleteLocalRef(getEnv(), textRef);
    DeleteLocalRef(getEnv(), objectClass);
    return result;
}

function getSystemProperty(name) {
    const systemClass = javaClass("java/lang/System");
    const valueRef = callStaticObject(systemClass, "getProperty", "(Ljava/lang/String;)Ljava/lang/String;", [javaString(name)]);
    const result = valueRef === null || valueRef.isNull() ? null : toJsString(valueRef);
    if (valueRef !== null && !valueRef.isNull()) {
        DeleteLocalRef(getEnv(), valueRef);
    }
    DeleteLocalRef(getEnv(), systemClass);
    return result;
}

function getAllThreads() {
    const threadClass = javaClass("java/lang/Thread");
    const mapClass = javaClass("java/util/Map");
    const setClass = javaClass("java/util/Set");
    const mapRef = callStaticObject(threadClass, "getAllStackTraces", "()Ljava/util/Map;", []);
    const keySetRef = callObject(mapRef, mapClass, "keySet", "()Ljava/util/Set;", []);
    const arrayRef = callObject(keySetRef, setClass, "toArray", "()[Ljava/lang/Object;", []);
    const length = GetArrayLength(getEnv(), arrayRef);
    checkException("GetArrayLength");

    const threads = [];
    for (let i = 0; i < length; i++) {
        const threadRef = GetObjectArrayElement(getEnv(), arrayRef, i);
        checkException("GetObjectArrayElement");
        threads.push(threadRef);
    }

    DeleteLocalRef(getEnv(), arrayRef);
    DeleteLocalRef(getEnv(), keySetRef);
    DeleteLocalRef(getEnv(), mapRef);
    DeleteLocalRef(getEnv(), setClass);
    DeleteLocalRef(getEnv(), mapClass);
    DeleteLocalRef(getEnv(), threadClass);
    return threads;
}

function describeLoaderChain(loaderRef) {
    const classLoaderClass = javaClass("java/lang/ClassLoader");
    const parts = [];
    let current = loaderRef;
    let depth = 0;

    while (current !== null && !current.isNull() && depth < 8) {
        parts.push(objectClassName(current) + " :: " + objectToString(current));
        const parent = tryCallObject(current, classLoaderClass, "getParent", "()Ljava/lang/ClassLoader;", []);
        if (parent === null || parent.isNull()) {
            break;
        }
        current = parent;
        depth++;
    }

    DeleteLocalRef(getEnv(), classLoaderClass);
    return parts.join(" -> ");
}

function testLoader(loaderRef) {
    const classLoaderClass = javaClass("java/lang/ClassLoader");
    const hits = [];

    for (let i = 0; i < candidateClassNames.length; i++) {
        const name = candidateClassNames[i];
        const loadedClass = tryCallObject(
            loaderRef,
            classLoaderClass,
            "loadClass",
            "(Ljava/lang/String;)Ljava/lang/Class;",
            [javaString(name)]
        );
        if (loadedClass !== null && !loadedClass.isNull()) {
            hits.push(name);
            DeleteLocalRef(getEnv(), loadedClass);
        }
    }

    DeleteLocalRef(getEnv(), classLoaderClass);
    return hits;
}

function inspectOnce() {
    const properties = [
        "java.version",
        "java.vendor",
        "java.class.path",
        "java.library.path",
        "sun.java.command"
    ];

    if (!watchMode) {
        for (let i = 0; i < properties.length; i++) {
            const key = properties[i];
            log("property " + key + " = " + (getSystemProperty(key) || "<null>"));
        }
    }

    const threadClass = javaClass("java/lang/Thread");
    const uniqueLoaders = {};
    const threads = getAllThreads();

    for (let i = 0; i < threads.length; i++) {
        const threadRef = threads[i];
        const nameRef = callObject(threadRef, threadClass, "getName", "()Ljava/lang/String;", []);
        const loaderRef = callObject(threadRef, threadClass, "getContextClassLoader", "()Ljava/lang/ClassLoader;", []);
        const threadName = toJsString(nameRef) || "<unnamed>";

        if (loaderRef !== null && !loaderRef.isNull()) {
            const description = describeLoaderChain(loaderRef);
            if (!uniqueLoaders[description]) {
                uniqueLoaders[description] = {
                    description: description,
                    threadNames: []
                };
            }
            uniqueLoaders[description].threadNames.push(threadName);
        }

        if (nameRef !== null && !nameRef.isNull()) {
            DeleteLocalRef(getEnv(), nameRef);
        }
        if (loaderRef !== null && !loaderRef.isNull()) {
            DeleteLocalRef(getEnv(), loaderRef);
        }
        DeleteLocalRef(getEnv(), threadRef);
    }

    const descriptions = Object.keys(uniqueLoaders).sort();
    log("discovered " + descriptions.length + " unique context classloader chains");

    for (let i = 0; i < descriptions.length; i++) {
        const key = descriptions[i];
        const loaderInfo = uniqueLoaders[key];
        const loaderLine = loaderInfo.description + " | threads=" + loaderInfo.threadNames.join(", ");

        if (!watchMode || !seenLoaderDescriptions[key]) {
            log("loader " + loaderLine);
            seenLoaderDescriptions[key] = true;
        }
    }

    const allThreads = getAllThreads();
    const testedLoaders = {};
    for (let i = 0; i < allThreads.length; i++) {
        const threadRef = allThreads[i];
        const loaderRef = callObject(threadRef, threadClass, "getContextClassLoader", "()Ljava/lang/ClassLoader;", []);
        if (loaderRef !== null && !loaderRef.isNull()) {
            const description = describeLoaderChain(loaderRef);
            if (!testedLoaders[description]) {
                testedLoaders[description] = true;
                const hits = testLoader(loaderRef);
                if (hits.length > 0) {
                    const hitLine = description + " => " + hits.join(", ");
                    if (!watchMode || !seenLoaderHits[hitLine]) {
                        log("candidate classes visible via " + hitLine);
                        seenLoaderHits[hitLine] = true;
                    }
                }
            }
            DeleteLocalRef(getEnv(), loaderRef);
        }
        DeleteLocalRef(getEnv(), threadRef);
    }

    DeleteLocalRef(getEnv(), threadClass);
}

function tick() {
    try {
        inspectOnce();
    } catch (error) {
        log("inspection failed: " + error.message);
        throw error;
    }

    if (watchMode) {
        setTimeout(tick, refreshDelayMs);
    }
}

setImmediate(tick);
