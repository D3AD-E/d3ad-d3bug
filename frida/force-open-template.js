"use strict";

let env = null;

function log(message) {
    console.log("[D3AD D3BUG][Frida][ForceOpen] " + message);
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
const GetMethodID = envFunction(33, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallObjectMethodA = envFunction(36, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallVoidMethodA = envFunction(63, "void", ["pointer", "pointer", "pointer", "pointer"]);
const GetStaticMethodID = envFunction(113, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const CallStaticObjectMethodA = envFunction(116, "pointer", ["pointer", "pointer", "pointer", "pointer"]);
const GetObjectClass = envFunction(31, "pointer", ["pointer", "pointer"]);
const NewStringUTF = envFunction(167, "pointer", ["pointer", "pointer"]);
const GetStringUTFChars = envFunction(169, "pointer", ["pointer", "pointer", "pointer"]);
const ReleaseStringUTFChars = envFunction(170, "void", ["pointer", "pointer", "pointer"]);
const GetArrayLength = envFunction(171, "int", ["pointer", "pointer"]);
const NewObjectArray = envFunction(172, "pointer", ["pointer", "int", "pointer", "pointer"]);
const GetObjectArrayElement = envFunction(173, "pointer", ["pointer", "pointer", "int"]);
const SetObjectArrayElement = envFunction(174, "void", ["pointer", "pointer", "int", "pointer"]);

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

function callVoid(instance, ownerClass, name, signature, values) {
    const method = GetMethodID(getEnv(), ownerClass, Memory.allocUtf8String(name), Memory.allocUtf8String(signature));
    checkException("GetMethodID(" + name + ")");
    if (method.isNull()) {
        throw new Error("Method not found: " + name + " " + signature);
    }

    CallVoidMethodA(getEnv(), instance, method, jvalueArray(values));
    checkException("CallVoidMethodA(" + name + ")");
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

function getMinecraftLoader() {
    const threadClass = javaClass("java/lang/Thread");
    const mapClass = javaClass("java/util/Map");
    const setClass = javaClass("java/util/Set");
    const classLoaderClass = javaClass("java/lang/ClassLoader");
    const minecraftClassName = NewStringUTF(getEnv(), Memory.allocUtf8String("net.minecraft.client.Minecraft"));
    checkException("NewStringUTF");

    const mapRef = callStaticObject(threadClass, "getAllStackTraces", "()Ljava/util/Map;", []);
    const keySetRef = callObject(mapRef, mapClass, "keySet", "()Ljava/util/Set;", []);
    const arrayRef = callObject(keySetRef, setClass, "toArray", "()[Ljava/lang/Object;", []);
    const length = GetArrayLength(getEnv(), arrayRef);
    checkException("GetArrayLength");

    const seen = {};
    let selected = null;

    for (let i = 0; i < length; i++) {
        const threadRef = GetObjectArrayElement(getEnv(), arrayRef, i);
        checkException("GetObjectArrayElement");
        const loaderRef = callObject(threadRef, threadClass, "getContextClassLoader", "()Ljava/lang/ClassLoader;", []);
        if (loaderRef !== null && !loaderRef.isNull()) {
            const key = objectToString(loaderRef);
            if (!seen[key]) {
                seen[key] = true;
                const loadedClass = tryCallObject(
                    loaderRef,
                    classLoaderClass,
                    "loadClass",
                    "(Ljava/lang/String;)Ljava/lang/Class;",
                    [minecraftClassName]
                );
                if (loadedClass !== null && !loadedClass.isNull()) {
                    log("Using loader " + objectClassName(loaderRef) + " :: " + objectToString(loaderRef));
                    selected = loaderRef;
                    DeleteLocalRef(getEnv(), loadedClass);
                    DeleteLocalRef(getEnv(), threadRef);
                    break;
                }
            }
            if (selected === null) {
                DeleteLocalRef(getEnv(), loaderRef);
            }
        }
        DeleteLocalRef(getEnv(), threadRef);
    }

    DeleteLocalRef(getEnv(), arrayRef);
    DeleteLocalRef(getEnv(), keySetRef);
    DeleteLocalRef(getEnv(), mapRef);
    DeleteLocalRef(getEnv(), classLoaderClass);
    DeleteLocalRef(getEnv(), setClass);
    DeleteLocalRef(getEnv(), mapClass);
    DeleteLocalRef(getEnv(), threadClass);
    DeleteLocalRef(getEnv(), minecraftClassName);

    if (selected === null) {
        throw new Error("Could not find a classloader that can load net.minecraft.client.Minecraft.");
    }

    return selected;
}

setImmediate(function () {
    const loader = getMinecraftLoader();
    const classLoaderClass = javaClass("java/lang/ClassLoader");
    const entryClass = callObject(
        loader,
        classLoaderClass,
        "loadClass",
        "(Ljava/lang/String;)Ljava/lang/Class;",
        [NewStringUTF(getEnv(), Memory.allocUtf8String("com.d3ad.deadd3bug.ClientEntrypoint"))]
    );
    const runtime = callStaticObject(entryClass, "getRuntime", "()Lcom/d3ad/deadd3bug/ClientRuntime;", []);
    const runtimeClass = GetObjectClass(getEnv(), runtime);
    checkException("GetObjectClass(runtime)");
    const minecraftClass = callObject(
        loader,
        classLoaderClass,
        "loadClass",
        "(Ljava/lang/String;)Ljava/lang/Class;",
        [NewStringUTF(getEnv(), Memory.allocUtf8String("net.minecraft.client.Minecraft"))]
    );
    const classClass = javaClass("java/lang/Class");
    const classArray = NewObjectArray(getEnv(), 1, classClass, NULL);
    checkException("NewObjectArray(Class)");
    SetObjectArrayElement(getEnv(), classArray, 0, minecraftClass);
    checkException("SetObjectArrayElement(Class)");
    const methodRef = callObject(
        runtimeClass,
        classClass,
        "getDeclaredMethod",
        "(Ljava/lang/String;[Ljava/lang/Class;)Ljava/lang/reflect/Method;",
        [NewStringUTF(getEnv(), Memory.allocUtf8String("toggleControlScreen")), classArray]
    );
    const accessibleObjectClass = javaClass("java/lang/reflect/AccessibleObject");
    callVoid(methodRef, accessibleObjectClass, "setAccessible", "(Z)V", [ptr(1)]);
    const fieldArray = callObject(minecraftClass, classClass, "getDeclaredFields", "()[Ljava/lang/reflect/Field;", []);
    const fieldArrayLength = GetArrayLength(getEnv(), fieldArray);
    checkException("GetArrayLength(Field[])");
    const fieldClass = javaClass("java/lang/reflect/Field");
    let minecraftInstance = NULL;
    for (let i = 0; i < fieldArrayLength; i++) {
        const fieldRef = GetObjectArrayElement(getEnv(), fieldArray, i);
        checkException("GetObjectArrayElement(Field)");
        callVoid(fieldRef, accessibleObjectClass, "setAccessible", "(Z)V", [ptr(1)]);
        const candidate = tryCallObject(fieldRef, fieldClass, "get", "(Ljava/lang/Object;)Ljava/lang/Object;", [NULL]);
        if (candidate !== null && !candidate.isNull()) {
            const candidateType = objectClassName(candidate);
            if (candidateType === "net.minecraft.client.Minecraft") {
                minecraftInstance = candidate;
                DeleteLocalRef(getEnv(), fieldRef);
                break;
            }
            DeleteLocalRef(getEnv(), candidate);
        }
        DeleteLocalRef(getEnv(), fieldRef);
    }
    if (minecraftInstance === NULL || minecraftInstance.isNull()) {
        throw new Error("Could not resolve Minecraft singleton instance reflectively.");
    }
    const objectClass = javaClass("java/lang/Object");
    const argArray = NewObjectArray(getEnv(), 1, objectClass, NULL);
    checkException("NewObjectArray(Object)");
    SetObjectArrayElement(getEnv(), argArray, 0, minecraftInstance);
    checkException("SetObjectArrayElement(Object)");
    callObject(methodRef, javaClass("java/lang/reflect/Method"), "invoke", "(Ljava/lang/Object;[Ljava/lang/Object;)Ljava/lang/Object;", [runtime, argArray]);
    log("Requested control screen open via reflected toggleControlScreen.");
    DeleteLocalRef(getEnv(), fieldClass);
    DeleteLocalRef(getEnv(), fieldArray);
    DeleteLocalRef(getEnv(), argArray);
    DeleteLocalRef(getEnv(), objectClass);
    DeleteLocalRef(getEnv(), minecraftInstance);
    DeleteLocalRef(getEnv(), accessibleObjectClass);
    DeleteLocalRef(getEnv(), methodRef);
    DeleteLocalRef(getEnv(), classArray);
    DeleteLocalRef(getEnv(), classClass);
    DeleteLocalRef(getEnv(), minecraftClass);
    DeleteLocalRef(getEnv(), loader);
    DeleteLocalRef(getEnv(), classLoaderClass);
    DeleteLocalRef(getEnv(), runtime);
    DeleteLocalRef(getEnv(), runtimeClass);
    DeleteLocalRef(getEnv(), entryClass);
});
