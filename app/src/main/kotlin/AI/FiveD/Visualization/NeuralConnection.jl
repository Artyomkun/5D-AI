module NeuralConnection

using LinearAlgebra
import .FiveDimensionalSystem: project_to_3d, calculate_connection_width

function update_connection(
    parent::Neural5D,
    child::Neural5D,
    time_value::Float64,
    probability_value::Float64,
)::NamedTuple
    parent_pos = project_to_3d(parent.position, time_value, probability_value)
    child_pos = project_to_3d(child.position, time_value, probability_value)

    sx, sy, sz = parent_pos[1] * 200, parent_pos[2] * 200, parent_pos[3] * 200
    ex, ey, ez = child_pos[1] * 200, child_pos[2] * 200, child_pos[3] * 200

    dx = ex - sx
    dy = ey - sy
    dz = ez - sz

    length_val = sqrt(dx^2 + dy^2 + dz^2)
    radius = calculate_connection_width(parent, child)

    translate_x = sx + dx / 2
    translate_y = sy + dy / 2
    translate_z = sz + dz / 2

    angle_x = rad2deg(atan(dy, sqrt(dx^2 + dz^2)))
    angle_y = rad2deg(atan(dx, dz))

    return (
        height = length_val,
        radius = radius,
        translate_x = translate_x,
        translate_y = translate_y,
        translate_z = translate_z,
        angle_x = angle_x,
        angle_y = angle_y,
    )
end

end # module NeuralConnection
