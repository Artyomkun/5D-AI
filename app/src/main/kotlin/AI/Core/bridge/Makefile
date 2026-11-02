# Makefile для моста Kotlin ↔ Julia через JNI + jlcxx

# Пути
JLCXX_DIR   = libcxxwrap-julia
JLCXX_INC   = $(JLCXX_DIR)/include
JLCXX_BUILD = $(JLCXX_DIR)/build

# Julia
JULIA_HOME  = C:/Users/selem/.julia/juliaup/julia-1.13.1+0.x64.w64.mingw32
JULIA_INC   = $(JULIA_HOME)/include/julia
JULIA_LIB   = $(JULIA_HOME)/lib

# JDK (JNI)
JAVA_HOME    = C:/Program Files/Zulu/zulu-21
JNI_INC      = "$(JAVA_HOME)/include"
JNI_INC_WIN  = "$(JAVA_HOME)/include/win32"
JNI_LIB      = "$(JAVA_HOME)/lib"

# Компилятор (MSVC)
CXX         = cl
CXXFLAGS    = /std:c++20 /EHsc /O2 /MD /nologo
INCLUDES    = /I"$(JLCXX_INC)" /I"$(JULIA_INC)" /I$(JNI_INC) /I$(JNI_INC_WIN)

# Цель
BUILD_DIR = build
TARGET    = $(BUILD_DIR)/bridge.dll

all: $(TARGET)

$(TARGET): bridge.cpp 
	@if not exist $(BUILD_DIR) mkdir $(BUILD_DIR)
	$(CXX) $(CXXFLAGS) $(INCLUDES) /LD bridge.cpp \
		/Fo:$(BUILD_DIR)/ \
		/link /LIBPATH:"$(JLCXX_BUILD)/Release" \
		/LIBPATH:"$(JULIA_LIB)" \
		/LIBPATH:$(JNI_LIB) cxxwrap_julia.lib libjulia.dll.a jvm.lib \
		/OUT:$(TARGET) \
		/PDB:$(BUILD_DIR)/bridge.pdb \
		/IMPLIB:$(BUILD_DIR)/bridge.lib

clean:
	del /Q *.obj *.dll *.lib *.exp 2>nul || exit 0

.PHONY: all clean