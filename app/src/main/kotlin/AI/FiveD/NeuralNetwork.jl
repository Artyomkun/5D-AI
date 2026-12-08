module NeuralNetwork

using Dates
using Random
using HTTP
using JSON3

mutable struct Neuron5D
    x::Float64
    y::Float64
    z::Float64
    layer::Int
    dimension::String
end

mutable struct Connection5D
    from::Neuron5D
    to::Neuron5D
    strength::Float64
end

const neural_server_url = "http://localhost:8081"

mutable struct NeuralNetwork5D
    neurons::Vector{Neuron5D}
    connections::Vector{Connection5D}
    animation_running::Bool
    animation_cycle::Int
end

NeuralNetwork5D() = NeuralNetwork5D(
    Neuron5D[],
    Connection5D[],
    false,
    0,
)

function init!(net::NeuralNetwork5D)
    empty!(net.neurons)
    empty!(net.connections)

    for i in 0:4
        layer_z = i * 100.0
        neurons_in_layer = 5 + i

        for j in 0:(neurons_in_layer - 1)
            neuron = Neuron5D(
                (j - neurons_in_layer / 2) * 80.0,
                (i - 2) * 60.0,
                layer_z,
                i,
                "D$(i + 1)",
            )
            push!(net.neurons, neuron)
        end
    end

    create_5d_connections!(net)
    return net
end

function create_5d_connections!(net::NeuralNetwork5D)
    n = length(net.neurons)
    n < 2 && return

    for i in 1:(n - 1)
        current = net.neurons[i]
        next = net.neurons[i + 1]
        strength = 0.3 + rand() * 0.7

        push!(net.connections, Connection5D(current, next, strength))
    end
end

function start_animation!(net::NeuralNetwork5D)
    net.animation_running = true
    net.animation_cycle = 0
end

function stop_animation!(net::NeuralNetwork5D)
    net.animation_running = false
end

function step_animation!(net::NeuralNetwork5D)
    net.animation_running || return

    for neuron in net.neurons
        neuron.x += rand() * 40.0 - 20.0
        neuron.y += rand() * 30.0 - 15.0
        neuron.z += rand() * 20.0 - 10.0
    end

    net.animation_cycle += 1
end

function add_random_neuron!(net::NeuralNetwork5D)
    new_neuron = Neuron5D(
        rand() * 400.0 - 200.0,
        rand() * 300.0 - 150.0,
        rand() * 400.0,
        rand(0:4),
        "D$(rand(1:5))",
    )
    push!(net.neurons, new_neuron)
    send_neuron_to_high_performance_server(new_neuron)
    return new_neuron
end

function send_neuron_to_high_performance_server(neuron::Neuron5D)
    Threads.@spawn begin
        try
            neuron_data = Dict(
                "id" => "neuron_$(time_ns() ÷ 1_000_000)",
                "x" => neuron.x,
                "y" => neuron.y,
                "z" => neuron.z,
                "layer" => neuron.layer,
                "dimension" => neuron.dimension,
                "activation" => rand(),
                "timestamp" => string(Dates.now()),
            )

            body = JSON3.write(neuron_data)

            response = HTTP.post(
                "$neural_server_url/neural/add",
                ["Content-Type" => "application/json; charset=utf-8"],
                body;
                connect_timeout=5,
                read_timeout=10,
            )

            if response.status == 200
                println("Neuron sent to high-performance server")
            else
                println("Failed to send neuron to server: $(response.status)")
            end
        catch e
            println("Error sending neuron to server: $e")
        end
    end
end

end # module NeuralNetwork