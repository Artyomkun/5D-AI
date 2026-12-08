# Makefile для моста Kotlin ↔ Julia через JNI + jlcxx (MSVC cl.exe)

# Пути
JLCXX_DIR   = libcxxwrap-julia
JLCXX_INC   = $(JLCXX_DIR)/include
JLCXX_BUILD = $(JLCXX_DIR)/build/Release

# Julia
JULIA_HOME  = C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32
JULIA_INC   = $(JULIA_HOME)/include/julia
JULIA_LIB   = $(JULIA_HOME)/lib

# JDK (JNI)
JAVA_HOME    = C:/Program Files/Zulu/zulu-21
JNI_INC      = "$(JAVA_HOME)/include"
JNI_INC_WIN  = "$(JAVA_HOME)/include/win32"
JNI_LIB      = "$(JAVA_HOME)/lib"

# MSVC
MSVC_ROOT   = C:/Program Files/Microsoft Visual Studio/18/Community/VC/Tools/MSVC/14.52.37025
MSVC_INC    = $(MSVC_ROOT)/include
MSVC_LIB    = $(MSVC_ROOT)/lib/x64
WINSDK_VER  = 10.0.26100.0
WINSDK_ROOT = C:/Program Files (x86)/Windows Kits/10
WINSDK_INC  = $(WINSDK_ROOT)/include/$(WINSDK_VER)
WINSDK_LIB  = $(WINSDK_ROOT)/lib/$(WINSDK_VER)

# Компилятор MSVC
CXX         = $(MSVC_ROOT)/bin/Hostx64/x64/cl.exe
CXXFLAGS    = /std:c++20 /EHsc /O2 /MD /nologo
INCLUDES    = /I"$(JLCXX_INC)" /I"$(JULIA_INC)" /I"$(JNI_INC)" /I"$(JNI_INC_WIN)" /I"$(MSVC_INC)" /I"$(WINSDK_INC)/ucrt" /I"$(WINSDK_INC)/um" /I"$(WINSDK_INC)/shared"
LIBPATHS    = /LIBPATH:"$(JLCXX_BUILD)" /LIBPATH:"$(JULIA_LIB)" /LIBPATH:"$(JNI_LIB)" /LIBPATH:"$(MSVC_LIB)" /LIBPATH:"$(WINSDK_LIB)/um/x64" /LIBPATH:"$(WINSDK_LIB)/ucrt/x64"

# Цель
BUILD_DIR = build
TARGET    = $(BUILD_DIR)/bridge.dll

all: $(TARGET)

$(TARGET): bridge.cpp 
	@if not exist $(BUILD_DIR) mkdir $(BUILD_DIR)
	$(CXX) $(CXXFLAGS) $(INCLUDES) /LD bridge.cpp \
		/Fo:$(BUILD_DIR)/ \
		/link $(LIBPATHS) cxxwrap_julia.lib libjulia.dll.a jvm.lib \
		/OUT:$(TARGET) \
		/PDB:$(BUILD_DIR)/bridge.pdb \
		/IMPLIB:$(BUILD_DIR)/bridge.lib

clean:
	del /Q *.obj *.dll *.lib *.exp 2>nul || exit 0

.PHONY: all clean
