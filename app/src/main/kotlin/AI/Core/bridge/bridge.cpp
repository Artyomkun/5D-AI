#include "jlcxx/jlcxx.hpp"
#include "jlcxx/functions.hpp"
#include <jni.h>
#include <julia.h>
#include <string>
#include <stdexcept>
#include <mutex>

static JavaVM* g_jvm = nullptr;
static jclass g_ml_models_class = nullptr;
static jmethodID g_predict_method = nullptr;
static jmethodID g_learn_method = nullptr;
static jmethodID g_export_weights_method = nullptr;
static std::mutex g_julia_mutex;
static bool g_julia_initialized = false;

class ScopedJNIEnv {
public:
    ScopedJNIEnv() {
        if (!g_jvm) {
            throw std::runtime_error("Android JVM is not available");
        }

        jint status = g_jvm->GetEnv(
            reinterpret_cast<void**>(&env_),
            JNI_VERSION_1_6
        );

        if (status == JNI_OK) {
            return;
        }

        if (status != JNI_EDETACHED) {
            throw std::runtime_error("GetEnv failed");
        }

        if (g_jvm->AttachCurrentThread(&env_, nullptr) != JNI_OK) {
            throw std::runtime_error("AttachCurrentThread failed");
        }

        attached_ = true;
    }

    ~ScopedJNIEnv() {
        if (attached_ && g_jvm) {
            g_jvm->DetachCurrentThread();
        }
    }

    ScopedJNIEnv(const ScopedJNIEnv&) = delete;
    ScopedJNIEnv& operator=(const ScopedJNIEnv&) = delete;

    JNIEnv* get() const {
        return env_;
    }

private:
    JNIEnv* env_ = nullptr;
    bool attached_ = false;
};

template<typename T>
class LocalRef {
public:
    LocalRef(JNIEnv* env, T ref)
        : env_(env), ref_(ref) {}

    ~LocalRef() {
        if (ref_) {
            env_->DeleteLocalRef(ref_);
        }
    }

    LocalRef(const LocalRef&) = delete;
    LocalRef& operator=(const LocalRef&) = delete;

    T get() const {
        return ref_;
    }

private:
    JNIEnv* env_;
    T ref_;
};

class UtfChars {
public:
    UtfChars(JNIEnv* env, jstring value)
        : env_(env), value_(value) {

        if (!value_) {
            throw std::runtime_error("Java string is null");
        }

        chars_ = env_->GetStringUTFChars(value_, nullptr);

        if (!chars_) {
            throw std::runtime_error("GetStringUTFChars failed");
        }
    }

    ~UtfChars() {
        if (chars_) {
            env_->ReleaseStringUTFChars(value_, chars_);
        }
    }

    UtfChars(const UtfChars&) = delete;
    UtfChars& operator=(const UtfChars&) = delete;

    std::string str() const {
        return std::string(chars_);
    }

private:
    JNIEnv* env_;
    jstring value_;
    const char* chars_ = nullptr;
};

static std::string java_to_string(JNIEnv* env, jstring value) {
    UtfChars chars(env, value);
    return chars.str();
}

static jstring string_to_java(JNIEnv* env, const std::string& value) {
    jstring result = env->NewStringUTF(value.c_str());

    if (!result) {
        throw std::runtime_error("NewStringUTF failed");
    }

    return result;
}

static void check_java_exception(JNIEnv* env, const char* operation) {
    if (!env->ExceptionCheck()) {
        return;
    }

    env->ExceptionClear();

    throw std::runtime_error(
        std::string("Java exception during ") + operation
    );
}

static void ensure_java_cache() {
    if (!g_ml_models_class ||
        !g_predict_method ||
        !g_learn_method ||
        !g_export_weights_method) {

        throw std::runtime_error(
            "MLModels JNI cache is not initialized"
        );
    }
}

static std::string ml_predict(
    const std::string& model_name,
    const std::string& input
) {
    ScopedJNIEnv scoped;
    JNIEnv* env = scoped.get();

    ensure_java_cache();

    LocalRef<jstring> j_model(
        env,
        string_to_java(env, model_name)
    );

    LocalRef<jstring> j_input(
        env,
        string_to_java(env, input)
    );

    LocalRef<jstring> j_result(
        env,
        static_cast<jstring>(
            env->CallStaticObjectMethod(
                g_ml_models_class,
                g_predict_method,
                j_model.get(),
                j_input.get()
            )
        )
    );

    check_java_exception(env, "MLModels.predict");

    if (!j_result.get()) {
        throw std::runtime_error("MLModels.predict returned null");
    }

    return java_to_string(env, j_result.get());
}

static void ml_learn(
    const std::string& topic,
    const std::string& information
) {
    ScopedJNIEnv scoped;
    JNIEnv* env = scoped.get();

    ensure_java_cache();

    LocalRef<jstring> j_topic(
        env,
        string_to_java(env, topic)
    );

    LocalRef<jstring> j_information(
        env,
        string_to_java(env, information)
    );

    env->CallStaticVoidMethod(
        g_ml_models_class,
        g_learn_method,
        j_topic.get(),
        j_information.get()
    );

    check_java_exception(env, "MLModels.learn");
}

static std::string export_weights(
    const std::string& model_name
) {
    ScopedJNIEnv scoped;
    JNIEnv* env = scoped.get();

    ensure_java_cache();

    LocalRef<jstring> j_model(
        env,
        string_to_java(env, model_name)
    );

    LocalRef<jstring> j_result(
        env,
        static_cast<jstring>(
            env->CallStaticObjectMethod(
                g_ml_models_class,
                g_export_weights_method,
                j_model.get()
            )
        )
    );

    check_java_exception(env, "MLModels.exportWeights");

    if (!j_result.get()) {
        throw std::runtime_error(
            "MLModels.exportWeights returned null"
        );
    }

    return java_to_string(env, j_result.get());
}

JLCXX_MODULE define_julia_module(jlcxx::Module& mod) {
    mod.method("ml_predict", &ml_predict);
    mod.method("ml_learn", &ml_learn);
    mod.method("export_weights", &export_weights);
}

static void check_julia_exception(const char* operation) {
    if (jl_exception_occurred()) {
        throw std::runtime_error(
            std::string("Julia exception during ") + operation
        );
    }
}

static void initialize_julia() {
    std::lock_guard<std::mutex> lock(g_julia_mutex);

    if (g_julia_initialized) {
        return;
    }

    jl_init();

    if (jl_exception_occurred()) {
        throw std::runtime_error("Julia runtime initialization failed");
    }

    jl_eval_string("using Pkg; Pkg.activate(\".\")");
    check_julia_exception("Pkg.activate");

    jl_eval_string("using FiveD");
    check_julia_exception("using FiveD");

    jl_eval_string("FiveD.autoDiscoverAndInitialize()");
    check_julia_exception("FiveD.autoDiscoverAndInitialize");

    g_julia_initialized = true;
}

static void throw_java_exception(
    JNIEnv* env,
    const char* class_name,
    const char* message
) {
    if (env->ExceptionCheck()) {
        return;
    }

    LocalRef<jclass> exception_class(
        env,
        env->FindClass(class_name)
    );

    if (exception_class.get()) {
        env->ThrowNew(exception_class.get(), message);
    }
}

// ------------------------------------------------------------
// JNI_OnLoad: ART provides the existing JavaVM
// ------------------------------------------------------------

extern "C" JNIEXPORT jint JNICALL
JNI_OnLoad(JavaVM* vm, void*) {
    g_jvm = vm;

    JNIEnv* env = nullptr;

    if (vm->GetEnv(
            reinterpret_cast<void**>(&env),
            JNI_VERSION_1_6
        ) != JNI_OK) {
        g_jvm = nullptr;
        return JNI_ERR;
    }

    jclass local_class = env->FindClass("AI/ML/MLModels");

    if (!local_class || env->ExceptionCheck()) {
        env->ExceptionClear();
        g_jvm = nullptr;
        return JNI_ERR;
    }

    g_ml_models_class = static_cast<jclass>(
        env->NewGlobalRef(local_class)
    );

    env->DeleteLocalRef(local_class);

    if (!g_ml_models_class) {
        g_jvm = nullptr;
        return JNI_ERR;
    }

    g_predict_method = env->GetStaticMethodID(
        g_ml_models_class,
        "predict",
        "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;"
    );

    g_learn_method = env->GetStaticMethodID(
        g_ml_models_class,
        "learn",
        "(Ljava/lang/String;Ljava/lang/String;)V"
    );

    g_export_weights_method = env->GetStaticMethodID(
        g_ml_models_class,
        "exportWeights",
        "(Ljava/lang/String;)Ljava/lang/String;"
    );

    if (env->ExceptionCheck() ||
        !g_predict_method ||
        !g_learn_method ||
        !g_export_weights_method) {

        env->ExceptionClear();
        env->DeleteGlobalRef(g_ml_models_class);

        g_ml_models_class = nullptr;
        g_jvm = nullptr;

        return JNI_ERR;
    }

    return JNI_VERSION_1_6;
}

extern "C" JNIEXPORT void JNICALL
JNI_OnUnload(JavaVM* vm, void*) {
    JNIEnv* env = nullptr;

    if (vm->GetEnv(
            reinterpret_cast<void**>(&env),
            JNI_VERSION_1_6
        ) == JNI_OK) {

        if (g_ml_models_class) {
            env->DeleteGlobalRef(g_ml_models_class);
        }
    }

    g_ml_models_class = nullptr;
    g_predict_method = nullptr;
    g_learn_method = nullptr;
    g_export_weights_method = nullptr;
    g_jvm = nullptr;
}

extern "C" JNIEXPORT jstring JNICALL
Java_AI_Core_UniversalAIApp_mlPredict(
    JNIEnv* env,
    jclass clazz,
    jstring model_name,
    jstring input
) {
    (void)clazz;

    if (!model_name || !input) {
        throw_java_exception(
            env,
            "java/lang/IllegalArgumentException",
            "model_name or input is null"
        );

        return nullptr;
    }

    try {
        const std::string model = java_to_string(env, model_name);
        const std::string text = java_to_string(env, input);

        const std::string result = ml_predict(model, text);

        return string_to_java(env, result);

    } catch (const std::exception& e) {
        throw_java_exception(
            env,
            "java/lang/RuntimeException",
            e.what()
        );

        return nullptr;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_AI_Core_UniversalAIApp_autoDiscoverAndInitialize(
    JNIEnv* env,
    jclass clazz
) {
    (void)clazz;

    try {
        initialize_julia();

    } catch (const std::exception& e) {
        throw_java_exception(
            env,
            "java/lang/RuntimeException",
            e.what()
        );
    }
}
