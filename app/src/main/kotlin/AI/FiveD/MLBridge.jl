module MLBridge

using CxxWrap

const BRIDGE_DIR = joinpath(@__DIR__, "..", "..", "Core", "bridge", "build")

@wrapmodule(() -> joinpath(BRIDGE_DIR, "bridge"))

function __init__()
    @initcxx
end

export init_jvm, ml_predict, ml_learn

end # module MLBridge