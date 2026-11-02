module Service

using Random
using LinearAlgebra

mutable struct NeuralNetworkService end

function create_sample_network(::NeuralNetworkService)::Vector{Neural5D}
    architecture = [3, 4, 4, 2]
    return build_network_recursive(architecture)
end

function build_network_recursive(
    architecture::Vector{Int},
    layer_index::Int = 1,
    parent::Union{Neural5D, Nothing} = nothing,
)::Vector{Neural5D}
    nodes = Neural5D[]
    layer_size = architecture[layer_index]

    for i in 0:(layer_size - 1)
        is_input = layer_index == 1
        is_output = layer_index == length(architecture)

        node = Neural5D(
            id = "layer_$(layer_index - 1)_neuron_$i",
            name = is_input ? "Input $i" : (is_output ? "Output $i" : "Hidden $(layer_index - 1)-$i"),
            modelType = is_input ? "Input" : (is_output ? "Output" : "Hidden"),
            position = calculate_node_position(layer_index - 1, i, length(architecture), layer_size),
            children = is_output ? Neural5D[] : build_network_recursive(architecture, layer_index + 1),
            parameters = Dict{String, Float64}(
                "connections" => is_output ? 0.0 : Float64(architecture[layer_index + 1]),
                "importance" => 0.5 + rand() * 0.5,
            ),
            activation = is_input ? "linear" : (is_output ? "sigmoid" : rand(["relu", "sigmoid", "tanh"])),
            color = is_input ? "#FF6B6B" : (is_output ? "#4ECDC4" : "#45B7D1"),
            description = is_input ? "Input neuron $i" : (is_output ? "Output neuron $i" : "Hidden neuron"),
            layerIndex = layer_index - 1,
            neuronIndex = i,
            networkArchitecture = architecture,
            isInput = is_input,
            isOutput = is_output,
        )
        push!(nodes, node)
    end

    return nodes
end

mutable struct DynamicNeuralNetwork
    layers::Vector{NeuralLayer}
end

DynamicNeuralNetwork() = DynamicNeuralNetwork(NeuralLayer[])

function create_random_network(layer_sizes::Int...)::DynamicNeuralNetwork
    network = DynamicNeuralNetwork()

    for i in 1:(length(layer_sizes) - 1)
        input_size = layer_sizes[i]
        output_size = layer_sizes[i + 1]

        weights = [[rand() * 2.0 - 1.0 for _ in 1:input_size] for _ in 1:output_size]
        biases = [rand() - 0.5 for _ in 1:output_size]

        add_layer!(
            network, 
            NeuralLayer(
                neurons = output_size, 
                activation = "sigmoid",
                weights = weights, 
                biases = biases
            )
        )
    end

    return network
end

add_layer!(network::DynamicNeuralNetwork, layer::NeuralLayer) = push!(network.layers, layer)

function forward_pass(network::DynamicNeuralNetwork, input::Vector{Float64})::Vector{Float64}
    current_output = input
    for layer in network.layers
        current_output = process_layer(current_output, layer)
    end
    return current_output
end

function process_layer(input::Vector{Float64}, layer::NeuralLayer)::Vector{Float64}
    return [
        begin
            sum_val = sum(layer.weights[i][j] * input[j] for j in 1:length(input)) + layer.biases[i]
            apply_activation(sum_val, layer.activation)
        end
        for i in 1:length(layer.weights)
    ]
end

function apply_activation(x::Float64, activation::String)::Float64
    if activation == "sigmoid"
        return 1.0 / (1.0 + exp(-x))
    elseif activation == "relu"
        return max(0.0, x)
    elseif activation == "tanh"
        return tanh(x)
    elseif activation == "leaky_relu"
        return x > 0 ? x : 0.01 * x
    else
        return x
    end
end

end # module Service