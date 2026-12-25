
# Android ARM64 cross-compilation (WSL / Linux)

ANDROID_NDK_ROOT ?= $(HOME)/Android/Sdk/ndk/android-ndk-r30-restored/android-ndk-r30

ANDROID_ABI       ?= arm64-v8a
ANDROID_API       ?= 26

ANDROID_TRIPLE    ?= aarch64-linux-android
ANDROID_HOST      ?= $(ANDROID_TRIPLE)

ANDROID_TOOLCHAIN := $(ANDROID_NDK_ROOT)/toolchains/llvm/prebuilt/linux-x86_64/bin

ANDROID_CC        := $(ANDROID_TOOLCHAIN)/$(ANDROID_TRIPLE)$(ANDROID_API)-clang
ANDROID_CXX       := $(ANDROID_TOOLCHAIN)/$(ANDROID_TRIPLE)$(ANDROID_API)-clang++
ANDROID_AR        := $(ANDROID_TOOLCHAIN)/llvm-ar
ANDROID_RANLIB    := $(ANDROID_TOOLCHAIN)/llvm-ranlib
ANDROID_STRIP     := $(ANDROID_TOOLCHAIN)/llvm-strip
ANDROID_SYSROOT   := $(ANDROID_TOOLCHAIN)/../sysroot

.PHONY: android-info android-check

android-info:
	@echo "NDK: $(ANDROID_NDK_ROOT)"
	@echo "ABI: $(ANDROID_ABI)"
	@echo "Target: $(ANDROID_TRIPLE)"
	@echo "API: $(ANDROID_API)"
	@echo "Host: $(ANDROID_HOST)"
	@echo "CC: $(ANDROID_CC)"
	@echo "CXX: $(ANDROID_CXX)"
	@echo "AR: $(ANDROID_AR)"
	@echo "Sysroot: $(ANDROID_SYSROOT)"

android-check:
	@test -d "$(ANDROID_NDK_ROOT)" || { echo "ERROR: NDK not found"; exit 1; }
	@test -x "$(ANDROID_CC)" || { echo "ERROR: Android Clang not executable"; exit 1; }
	@test -x "$(ANDROID_CXX)" || { echo "ERROR: Android Clang++ not executable"; exit 1; }
	@test -x "$(ANDROID_AR)" || { echo "ERROR: llvm-ar not executable"; exit 1; }
	@test -x "$(ANDROID_RANLIB)" || { echo "ERROR: llvm-ranlib not executable"; exit 1; }
	@echo "Android toolchain: OK"
	@$(ANDROID_CC) --version | head -n 1
	@echo "Sysroot: $$($(ANDROID_CC) --print-sysroot)"
