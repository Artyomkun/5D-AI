module MLBridge

using CxxWrap

const BRIDGE_DIR = joinpath(@__DIR__, "..", "..", "Core", "bridge", "build")

@wrapmodule(() -> joinpath(BRIDGE_DIR, "bridge"))

function __init__()
    @initcxx
end

export ml_predict, ml_learn, export_weights

end # module MLBridge