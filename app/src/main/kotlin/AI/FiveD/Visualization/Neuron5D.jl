module Neuron5D

using LinearAlgebra
import .FiveDimensionalSystem: project_to_5d, project_to_3d

mutable struct Neuron5DModel
    node::Neural5D
    time_value::Float64
    probability_value::Float64
end

Neuron5DModel(node::Neural5D) = Neuron5DModel(node, 0.0, 1.0)

function calculate_5d_neuron_size(node::Neural5D)::Float64
    connections = get(node.parameters, "connections", 1.0)
    importance = get(node.parameters, "importance", 1.0)
    activation = node.currentActivation
    return 6.0 + log(connections * importance + 1.0) * 2.0 + activation * 3.0
end

function get_5d_neuron_color(node::Neural5D)::String
    if node.isInput
        return "#FF5252"
    elseif node.isOutput
        return "#4FC3F7"
    else
        return node.color
    end
end

function update_5d_position(m::Neuron5DModel)::NamedTuple
    projected = project_to_3d(m.node.position, m.time_value, m.probability_value)

    return (
        translate_x = projected[1] * 200,
        translate_y = projected[2] * 200,
        translate_z = projected[3] * 200,
    )
end

function create_5d_dendrite_coords(index::Int, total::Int)::NamedTuple
    base_angle = 2.0 * π * index / total

    return (
        main_angle = rad2deg(base_angle),
        fourth_angle = rad2deg(base_angle + π / 4),
        fifth_angle = rad2deg(base_angle - π / 4),
    )
end

function create_5d_synapse_coords(index::Int, total::Int, neuron_size::Float64)::NamedTuple
    base_angle = 2.0 * π * index / total

    return (
        translate_x = cos(base_angle) * 8.0,
        translate_y = neuron_size + 20.0,
        translate_z = sin(base_angle) * 8.0,
    )
end

function create_quantum_fluctuations_coords()::Vector{NamedTuple}
    return [
        (
            translate_x = cos(2.0 * π * i / 8) * 8.0,
            translate_y = sin(2.0 * π * i / 8 * 2) * 3.0,
            translate_z = sin(2.0 * π * i / 8) * 8.0,
        )
        for i in 0:7
    ]
end

function update_5d_position(node::Neural5D, time_value::Float64, probability_value::Float64)
    projected = project_to_5d(node.position, time_value, probability_value)

    translate_x = projected[1] * 200
    translate_y = projected[2] * 200
    translate_z = projected[3] * 200

    t = node.position[4]
    p = node.position[5]

    rotate_y = t * 180 + time_value * 36
    scale = 0.8 + p * 0.4

    return (
        translate_x = translate_x,
        translate_y = translate_y,
        translate_z = translate_z,
        rotate_y = rotate_y,
        scale_x = scale,
        scale_y = scale,
        scale_z = scale,
    )
end

end # module Neuron5D
