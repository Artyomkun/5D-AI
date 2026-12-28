# Makefile для моста Kotlin ↔ Julia через JNI + jlcxx (Android NDK / Clang)

ANDROID_NDK_ROOT ?= $(HOME)/Android/Sdk/ndk/android-ndk-r30-restored/android-ndk-r30
TOOLCHAIN_BIN    = $(ANDROID_NDK_ROOT)/toolchains/llvm/prebuilt/linux-x86_64/bin

# Целевая платформа
ANDROID_TRIPLE   = aarch64-linux-android
ANDROID_API      = 26

# Компилятор
CXX              = $(TOOLCHAIN_BIN)/$(ANDROID_TRIPLE)$(ANDROID_API)-clang++

# Julia
JULIA_HOME       = /home/selem/.julia/juliaup/julia-1.13.4+0.x64.linux.gnu
JULIA_INC        = $(JULIA_HOME)/include/julia
JULIA_LIB        = $(JULIA_HOME)/lib

# jlcxx
JLCXX_DIR        = libcxxwrap-julia
JLCXX_INC        = $(JLCXX_DIR)/include
JLCXX_LIB        = $(JLCXX_DIR)/build/lib

# JDK
JAVA_HOME		 = /usr/lib/jvm/zulu-25
JNI_INC          = $(JAVA_HOME)/include
JNI_INC_LINUX    = $(JAVA_HOME)/include/linux

# Флаги компиляции
CXXFLAGS         = -std=c++20 -O2 -fPIC -Wall
INCLUDES         = -I$(JLCXX_INC) -I$(JULIA_INC) -I$(JNI_INC) -I$(JNI_INC_LINUX)
LDFLAGS          = -L$(JULIA_LIB) -L$(JLCXX_LIB) -ljulia -lcxxwrap_julia

# Цель
BUILD_DIR        = build
TARGET           = $(BUILD_DIR)/libbridge.so

all: $(TARGET)

$(TARGET): bridge.cpp
	@mkdir -p $(BUILD_DIR)
	$(CXX) $(CXXFLAGS) $(INCLUDES) -shared bridge.cpp \
		-o $(TARGET) \
		$(LDFLAGS)

clean:
	rm -rf $(BUILD_DIR)

.PHONY: all clean