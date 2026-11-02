#include "jlcxx/jlcxx.hpp"
#include <jni.h>
#include <string>
#include <stdexcept>
#include <vector>

static JavaVM* g_jvm = nullptr;
static JNIEnv* g_env = nullptr;
static std::vector<std::string> g_vm_option_strings;
static std::vector<JavaVMOption> g_vm_options;

static JNIEnv* get_env() {
    if (!g_jvm) throw std::runtime_error("JVM not initialized");
    JNIEnv* env = nullptr;
    jint res = g_jvm->GetEnv((void**)&env, JNI_VERSION_12);
    if (res == JNI_ETACHED) {
        if (g_jvm->AttachCurrentThread((void**)&env, nullptr) != JNI_OK) {
            throw std::runtime_error("Failed to attach thread to JVM");
        }
    }
    if (!env) throw std::runtime_error("JNIEnv is null");
    return env;
}

static void init_jvm(const std::string& classpath) {
    if (g_jvm) return;

    g_vm_option_strings.clear();
    g_vm_option_strings.push_back("-Djava.class.path=" + classpath);
    g_vm_option_strings.push_back("-Xmx2G");
    g_vm_option_strings.push_back("--add-opens=java.base/java.lang=ALL-UNNAMED");

    g_vm_options.clear();
    for (auto& s : g_vm_option_strings) {
        g_vm_options.push_back({ const_cast<char*>(s.c_str()), nullptr });
    }

    JavaVMInitArgs vm_args;
    vm_args.version = JNI_VERSION_12;
    vm_args.nOptions = static_cast<jint>(g_vm_options.size());
    vm_args.options = g_vm_options.data();
    vm_args.ignoreUnrecognized = JNI_FALSE;

    jint res = JNI_CreateJavaVM(&g_jvm, (void**)&g_env, &vm_args);
    if (res != JNI_OK) throw std::runtime_error("Failed to create JVM");
}

static std::string ml_predict(const std::string& model_name, const std::string& input) {
    JNIEnv* env = get_env();

    jclass cls = env->FindClass("AI/ML/MLModels");
    if (!cls) throw std::runtime_error("Class AI.ML.MLModels not found");

    jmethodID mid = env->GetStaticMethodID(
        cls, "predict", "(Ljava/lang/String;Ljava/lang/String;)Ljava/lang/String;");
    if (!mid) throw std::runtime_error("Method predict not found");

    jstring j_model = env->NewStringUTF(model_name.c_str());
    jstring j_input = env->NewStringUTF(input.c_str());

    jstring j_result = (jstring)env->CallStaticObjectMethod(cls, mid, j_model, j_input);

    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();
        env->ExceptionClear();
        env->DeleteLocalRef(j_model);
        env->DeleteLocalRef(j_input);
        throw std::runtime_error("Java exception in ml_predict");
    }

    const char* utf = env->GetStringUTFChars(j_result, nullptr);
    std::string result(utf);
    env->ReleaseStringUTFChars(j_result, utf);

    env->DeleteLocalRef(j_model);
    env->DeleteLocalRef(j_input);
    env->DeleteLocalRef(j_result);

    return result;
}

static void ml_learn(const std::string& topic, const std::string& information) {
    JNIEnv* env = get_env();

    jclass cls = env->FindClass("AI/ML/MLModels");
    if (!cls) throw std::runtime_error("Class AI.ML.MLModels not found");

    jmethodID mid = env->GetStaticMethodID(cls, "learn", "(Ljava/lang/String;Ljava/lang/String;)V");
    if (!mid) throw std::runtime_error("Method learn not found");

    jstring j_topic = env->NewStringUTF(topic.c_str());
    jstring j_info = env->NewStringUTF(information.c_str());

    env->CallStaticVoidMethod(cls, mid, j_topic, j_info);

    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();
        env->ExceptionClear();
        env->DeleteLocalRef(j_topic);
        env->DeleteLocalRef(j_info);
        throw std::runtime_error("Java exception in ml_learn");
    }

    env->DeleteLocalRef(j_topic);
    env->DeleteLocalRef(j_info);
}

static std::string export_weights(const std::string& model_name) {
    JNIEnv* env = get_env();

    jclass cls = env->FindClass("AI/ML/MLModels");
    if (!cls) throw std::runtime_error("Class AI.ML.MLModels not found");

    jmethodID mid = env->GetStaticMethodID(cls, "exportWeights", "(Ljava/lang/String;)Ljava/lang/String;");
    if (!mid) throw std::runtime_error("Method exportWeights not found");

    jstring j_model = env->NewStringUTF(model_name.c_str());
    jstring j_result = (jstring)env->CallStaticObjectMethod(cls, mid, j_model);

    if (env->ExceptionCheck()) {
        env->ExceptionDescribe();
        env->ExceptionClear();
        env->DeleteLocalRef(j_model);
        throw std::runtime_error("Java exception in export_weights");
    }
    if (!j_result) {
        env->DeleteLocalRef(j_model);
        throw std::runtime_error("exportWeights returned null");
    }

    const char* utf = env->GetStringUTFChars(j_result, nullptr);
    std::string result(utf);
    env->ReleaseStringUTFChars(j_result, utf);
    env->DeleteLocalRef(j_model);
    env->DeleteLocalRef(j_result);
    return result;
}

JLCXX_MODULE define_julia_module(jlcxx::Module& mod) {
    mod.method("init_jvm", &init_jvm);
    mod.method("ml_predict", &ml_predict);
    mod.method("ml_learn", &ml_learn);
    mod.method("export_weights", &export_weights);
}

static bool g_julia_initialized = false;

extern "C" JNIEXPORT void JNICALL
Java_AI_Core_UniversalAIApp_autoDiscoverAndInitialize(JNIEnv* env, jclass clazz) {
    (void)env;
    (void)clazz;
    try {
        // Инициализация Julia runtime (только один раз)
        if (!g_julia_initialized) {
            jl_init();
            g_julia_initialized = true;
        }

        // Загружаем модуль FiveDimensionalSystem из файла
        jl_eval_string("include(\"app/src/main/kotlin/AI/FiveD/Visualization/FiveDimensionalSystem.jl\")");
        jl_eval_string("using .FiveDimensionalSystem");

        // Прямой вызов Julia-функции autoDiscoverAndInitialize()
        jlcxx::JuliaFunction func("FiveDimensionalSystem.autoDiscoverAndInitialize");
        func();
    } catch (const std::exception& e) {
        throw std::runtime_error(std::string("Julia autoDiscoverAndInitialize failed: ") + e.what());
    }
}
