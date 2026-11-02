module NeuralModels

using Random
using LinearAlgebra

struct Neural5D
    id::String
    name::String
    modelType::String
    position::Vector{Float64}
    children::Vector{Neural5D}
    parameters::Dict{String, Float64}
    activation::String
    color::String
    description::String
    layerIndex::Int
    neuronIndex::Int
    networkArchitecture::Vector{Int}
    currentActivation::Float64
    isInput::Bool
    isOutput::Bool
end

function Neural5D(
    ;
    id::String,
    name::String,
    modelType::String,
    position::Vector{Float64},
    children::Vector{Neural5D} = Neural5D[],
    parameters::Dict{String, Float64} = Dict{String, Float64}(),
    activation::String = "sigmoid",
    color::String = "#4CAF50",
    description::String = "",
    layerIndex::Int = 0,
    neuronIndex::Int = 0,
    networkArchitecture::Vector{Int} = Int[],
    currentActivation::Float64 = 0.0,
    isInput::Bool = false,
    isOutput::Bool = false,
)
    Neural5D(
        id,
        name, 
        modelType, 
        position, 
        children, 
        parameters, 
        activation,
        color, 
        description, 
        layerIndex, 
        neuronIndex, 
        networkArchitecture,
        currentActivation, 
        isInput, 
        isOutput
    )
end

function get_neuron_type(n::Neural5D)::String
    if n.layerIndex == 0
        return "input"
    elseif n.layerIndex == length(n.networkArchitecture) - 1
        return "output"
    else
        return "hidden_$(n.layerIndex)"
    end
end

get_total_neurons(n::Neural5D)::Int = sum(n.networkArchitecture)

function get_layer_size(n::Neural5D)::Int
    idx = n.layerIndex + 1
    return 1 <= idx <= length(n.networkArchitecture) ? n.networkArchitecture[idx] : 0
end

struct NeuralLayer
    neurons::Int
    activation::String
    weights::Vector{Vector{Float64}}
    biases::Vector{Float64}
end

function NeuralLayer(;
    neurons::Int,
    activation::String = "sigmoid",
    weights::Vector{Vector{Float64}} = Vector{Float64}[],
    biases::Vector{Float64} = Float64[],
)
    NeuralLayer(neurons, activation, weights, biases)
end

end # module NeuralModels