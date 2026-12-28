# ============================================================
# Julia 1.13.4 — Android ARM64 Build System
#
# Host:       Ubuntu WSL x86_64
# Target:     Android arm64-v8a
# API:        26
# NDK:        R30
# Build:      Cross-compilation
# Runtime:    AOT policy, no device JIT
# ============================================================

.DEFAULT_GOAL := help
SHELL := /bin/bash
.SHELLFLAGS := -eu -o pipefail -c

# ------------------------------------------------------------
# Paths
# ------------------------------------------------------------

BRIDGE_DIR := $(abspath $(dir $(lastword $(MAKEFILE_LIST))))

JULIA_SRC ?= $(BRIDGE_DIR)/julia-1.13.4-android
BUILD_ROOT ?= $(BRIDGE_DIR)/build/android-arm64
STAGING_ROOT ?= $(BRIDGE_DIR)/staging/android-arm64

# ------------------------------------------------------------
# Target configuration
# ------------------------------------------------------------

JULIA_VERSION := 1.13.4

ANDROID_ABI ?= arm64-v8a
ANDROID_API ?= 26
ANDROID_PLATFORM := android-$(ANDROID_API)

ANDROID_TRIPLE ?= aarch64-linux-android
ANDROID_HOST := $(ANDROID_TRIPLE)

TARGET_ARCH := aarch64
TARGET_OS := Android

# ------------------------------------------------------------
# Android NDK R30
# ------------------------------------------------------------

ANDROID_NDK_ROOT ?= $(HOME)/Android/Sdk/ndk/android-ndk-r30-restored/android-ndk-r30
ANDROID_NDK_HOME := $(ANDROID_NDK_ROOT)

NDK_HOST_TAG := linux-x86_64

NDK_TOOLCHAIN := $(ANDROID_NDK_ROOT)/toolchains/llvm/prebuilt/$(NDK_HOST_TAG)
NDK_BIN := $(NDK_TOOLCHAIN)/bin

ANDROID_TOOLCHAIN_FILE := \
	$(ANDROID_NDK_ROOT)/build/cmake/android.toolchain.cmake

ANDROID_CC := $(NDK_BIN)/$(ANDROID_TRIPLE)$(ANDROID_API)-clang
ANDROID_CXX := $(NDK_BIN)/$(ANDROID_TRIPLE)$(ANDROID_API)-clang++

ANDROID_AR := $(NDK_BIN)/llvm-ar
ANDROID_RANLIB := $(NDK_BIN)/llvm-ranlib
ANDROID_STRIP := $(NDK_BIN)/llvm-strip
ANDROID_NM := $(NDK_BIN)/llvm-nm
ANDROID_OBJCOPY := $(NDK_BIN)/llvm-objcopy
ANDROID_READELF := $(NDK_BIN)/llvm-readelf
ANDROID_LD := $(NDK_BIN)/ld.lld

ANDROID_SYSROOT := $(ANDROID_NDK_ROOT)/toolchains/llvm/prebuilt/linux-x86_64/sysroot

# ------------------------------------------------------------
# Host toolchain — Ubuntu WSL
# ------------------------------------------------------------

HOST_CC ?= gcc
HOST_CXX ?= g++

CMAKE ?= /usr/bin/cmake
NINJA ?= /usr/bin/ninja

HOST_JULIA ?= \
	$(HOME)/.julia/juliaup/julia-1.13.4+0.x64.linux.gnu/bin/julia

HOST_BUILD_TRIPLE := $(shell $(HOST_CC) -dumpmachine 2>/dev/null)

# ------------------------------------------------------------
# Build configuration
# ------------------------------------------------------------

BUILD_TYPE ?= Release
CMAKE_GENERATOR := Ninja

# Device execution policy.
# This is a requirement, not proof that Julia JIT is disabled.
ANDROID_JIT_POLICY := disabled
ANDROID_CODEGEN_POLICY := AOT

# Preserve all dependencies and functionality.
PRESERVE_DEPENDENCIES := 1
PRESERVE_STDLIB := 1
PRESERVE_EXAMPLES := 1

# ------------------------------------------------------------
# Export NDK environment
# ------------------------------------------------------------

export ANDROID_NDK_ROOT
export ANDROID_NDK_HOME

export ANDROID_ABI
export ANDROID_API
export ANDROID_PLATFORM
export ANDROID_TRIPLE

export ANDROID_CC
export ANDROID_CXX
export ANDROID_AR
export ANDROID_RANLIB
export ANDROID_STRIP
export ANDROID_SYSROOT

# Host and target compilers intentionally remain separate.
# Do not globally export Android CC/CXX as generic CC/CXX.

# ------------------------------------------------------------
# Help
# ------------------------------------------------------------

.PHONY: help
.PHONY: check check-host check-ndk check-julia check-tools
.PHONY: config dirs
.PHONY: android-info android-check

help:
	@echo "Julia $(JULIA_VERSION) Android ARM64 Build System"
	@echo ""
	@echo "Targets:"
	@echo "  help          Show available targets"
	@echo "  config        Display build configuration"
	@echo "  check         Validate complete toolchain"
	@echo "  check-host    Validate host tools"
	@echo "  check-ndk     Validate Android NDK"
	@echo "  check-julia   Validate Julia source and host runtime"
	@echo "  check-tools   Validate host and Android tools"
	@echo "  android-info  Display Android toolchain"
	@echo "  android-check Validate Android cross-compiler"
	@echo "  dirs          Create build directories"

# ------------------------------------------------------------
# Host validation
# ------------------------------------------------------------

check-host:
	@command -v "$(HOST_CC)" >/dev/null || \
		{ echo "ERROR: Host C compiler missing"; exit 1; }

	@command -v "$(HOST_CXX)" >/dev/null || \
		{ echo "ERROR: Host C++ compiler missing"; exit 1; }

	@test -x "$(CMAKE)" || \
		{ echo "ERROR: CMake missing: $(CMAKE)"; exit 1; }

	@test -x "$(NINJA)" || \
		{ echo "ERROR: Ninja missing: $(NINJA)"; exit 1; }

	@test -x "$(HOST_JULIA)" || \
		{ echo "ERROR: Host Julia missing: $(HOST_JULIA)"; exit 1; }

	@echo "Host toolchain: OK"
	@echo "Host triple: $(HOST_BUILD_TRIPLE)"
	@$(CMAKE) --version | head -n 1
	@$(NINJA) --version

# ------------------------------------------------------------
# Android validation
# ------------------------------------------------------------

android-info:
	@echo "========== ANDROID TOOLCHAIN =========="
	@echo "NDK:       $(ANDROID_NDK_ROOT)"
	@echo "ABI:       $(ANDROID_ABI)"
	@echo "Target:    $(ANDROID_TRIPLE)"
	@echo "API:       $(ANDROID_API)"
	@echo "Host tag:  $(NDK_HOST_TAG)"
	@echo "CC:        $(ANDROID_CC)"
	@echo "CXX:       $(ANDROID_CXX)"
	@echo "AR:        $(ANDROID_AR)"
	@echo "RANLIB:    $(ANDROID_RANLIB)"
	@echo "Sysroot:   $(ANDROID_SYSROOT)"

android-check:
	@test -d "$(ANDROID_NDK_ROOT)" || \
		{ echo "ERROR: NDK directory missing"; exit 1; }

	@test -f "$(ANDROID_NDK_ROOT)/source.properties" || \
		{ echo "ERROR: NDK metadata missing"; exit 1; }

	@test -f "$(ANDROID_TOOLCHAIN_FILE)" || \
		{ echo "ERROR: Android CMake toolchain missing"; exit 1; }

	@test -x "$(ANDROID_CC)" || \
		{ echo "ERROR: Android C compiler missing: $(ANDROID_CC)"; exit 1; }

	@test -x "$(ANDROID_CXX)" || \
		{ echo "ERROR: Android C++ compiler missing: $(ANDROID_CXX)"; exit 1; }

	@test -x "$(ANDROID_AR)" || \
		{ echo "ERROR: llvm-ar missing"; exit 1; }

	@test -x "$(ANDROID_RANLIB)" || \
		{ echo "ERROR: llvm-ranlib missing"; exit 1; }

	@test -x "$(ANDROID_STRIP)" || \
		{ echo "ERROR: llvm-strip missing"; exit 1; }

	@test -n "$(ANDROID_SYSROOT)" || \
		{ echo "ERROR: Android sysroot unavailable"; exit 1; }

	@echo "Android NDK: OK"
	@$(ANDROID_CC) --version | head -n 1
	@$(ANDROID_CXX) --version | head -n 1
	@echo "Sysroot: $(ANDROID_SYSROOT)"

check-ndk: android-check

# ------------------------------------------------------------
# Julia source validation
# ------------------------------------------------------------

check-julia:
	@test -d "$(JULIA_SRC)/src" || \
		{ echo "ERROR: Julia source directory missing"; exit 1; }

	@test -f "$(JULIA_SRC)/Makefile" || \
		{ echo "ERROR: Julia Makefile missing"; exit 1; }

	@echo "Julia source: OK"

	@$(HOST_JULIA) --startup-file=no -e \
		'@assert VERSION == v"1.13.4"; println("Host Julia: ", VERSION, " / ", Sys.MACHINE)'

# ------------------------------------------------------------
# Combined validation
# ------------------------------------------------------------

check-tools: check-host check-ndk

check: check-tools check-julia
	@echo ""
	@echo "All toolchain checks passed."

# ------------------------------------------------------------
# Configuration report
# ------------------------------------------------------------

config:
	@echo "========== JULIA =========="
	@echo "Version:       $(JULIA_VERSION)"
	@echo "Source:        $(JULIA_SRC)"
	@echo "Host Julia:    $(HOST_JULIA)"
	@echo ""
	@echo "========== HOST =========="
	@echo "Host CC:       $(HOST_CC)"
	@echo "Host CXX:      $(HOST_CXX)"
	@echo "Host triple:   $(HOST_BUILD_TRIPLE)"
	@echo ""
	@echo "========== ANDROID =========="
	@echo "Target:        $(ANDROID_TRIPLE)"
	@echo "ABI:           $(ANDROID_ABI)"
	@echo "API:           $(ANDROID_API)"
	@echo "NDK:           $(ANDROID_NDK_ROOT)"
	@echo "Toolchain:     $(ANDROID_TOOLCHAIN_FILE)"
	@echo "Sysroot:       $(ANDROID_SYSROOT)"
	@echo ""
	@echo "========== COMPILERS =========="
	@echo "Android CC:    $(ANDROID_CC)"
	@echo "Android CXX:   $(ANDROID_CXX)"
	@echo "Android AR:    $(ANDROID_AR)"
	@echo "Android RANLIB: $(ANDROID_RANLIB)"
	@echo ""
	@echo "========== BUILD =========="
	@echo "Build root:    $(BUILD_ROOT)"
	@echo "Staging:       $(STAGING_ROOT)"
	@echo "CMake:         $(CMAKE)"
	@echo "Ninja:         $(NINJA)"
	@echo "Generator:     $(CMAKE_GENERATOR)"
	@echo "Build type:    $(BUILD_TYPE)"
	@echo ""
	@echo "========== EXECUTION POLICY =========="
	@echo "Device JIT:    $(ANDROID_JIT_POLICY)"
	@echo "Codegen:       $(ANDROID_CODEGEN_POLICY)"
	@echo "Dependencies:  preserved"
	@echo "Stdlib:        preserved"
	@echo "Examples:      preserved"

# ------------------------------------------------------------
# Build directories
# ------------------------------------------------------------

dirs:
	@mkdir -p "$(BUILD_ROOT)"
	@mkdir -p "$(STAGING_ROOT)"
	@echo "Build directories created."