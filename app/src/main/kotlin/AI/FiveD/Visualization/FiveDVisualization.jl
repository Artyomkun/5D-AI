module FiveDVisualization

using Plots
using LinearAlgebra
import .NeuralModels: Neural5D
import .FiveDimensionalSystem: project_to_3d, calculate_connection_width, calculate_5d_distance
import .Neuron5D: calculate_5d_neuron_size, get_5d_neuron_color, update_5d_position

export render_5d_network, render_5d_animation, export_5d_scatter

""" Отрисовать 5D нейросеть: нейроны как точки в 3D (проекция из 5D), связи как линии """
function render_5d_network(neurons::Vector{Neural5D}, connections::Vector{NamedTuple};
                           time_value::Float64 = 0.0,
                           probability_value::Float64 = 1.0,
                           save_path::Union{String, Nothing} = nothing)

    # Подготовка данных для отрисовки нейронов
    xs = Float64[]
    ys = Float64[]
    zs = Float64[]
    colors = String[]
    sizes = Float64[]
    labels = String[]

    for n in neurons
        pos = project_to_3d(n.position, time_value, probability_value)
        push!(xs, pos[1])
        push!(ys, pos[2])
        push!(zs, pos[3])
        push!(colors, get_5d_neuron_color(n))
        push!(sizes, calculate_5d_neuron_size(n))
        push!(labels, n.name)
    end

    # Подготовка связей
    line_traces = Plots.Plot[]
    for c in connections
        p1 = project_to_3d(c.from.position, time_value, probability_value)
        p2 = project_to_3d(c.to.position, time_value, probability_value)
        width = calculate_connection_width(c.from, c.to)
        push!(line_traces, plot([p1[1], p2[1]], [p1[2], p2[2]], [p1[3], p2[3]],
                                linewidth = width * 3,
                                linecolor = :gray,
                                label = "",
                                seriestype = :path3d))
    end

    # Точки нейронов
    scatter_plot = scatter(xs, ys, zs;
                           marker_color = colors,
                           markersize = sizes,
                           label = labels,
                           seriestype = :scatter3d,
                           title = "5D AI Neural Network Visualization",
                           xlabel = "X (пространство)",
                           ylabel = "Y (пространство)",
                           zlabel = "Z (пространство)",
                           camera = (45, 30))

    # Объединить со связями
    result = plot(scatter_plot, line_traces...;
                  layout = (1, 1),
                  size = (1000, 800),
                  legend = :topleft)

    if save_path !== nothing
        savefig(result, save_path)
        println("[FiveDVisualization] Saved to $save_path")
    end

    return result
end

""" Отрисовать 5D сеть из Neural5D объектов с автоматическим построением связей """
function render_5d_network(network_neurons::Vector{Neural5D};
                           time_value::Float64 = 0.0,
                           probability_value::Float64 = 1.0,
                           save_path::Union{String, Nothing} = nothing)

    # Построить связи между соседними слоями
    connections = NamedTuple[]
    layers = Dict{Int, Vector{Neural5D}}()
    for n in network_neurons
        push!(get!(layers, n.layerIndex, Neural5D[]), n)
    end

    sorted_layers = sort(collect(layers); by = x -> x[1])
    for li in 1:(length(sorted_layers) - 1)
        current_layer = sorted_layers[li][2]
        next_layer = sorted_layers[li + 1][2]
        for parent in current_layer
            for child in next_layer
                push!(connections, (from = parent, to = child))
            end
        end
    end

    return render_5d_network(network_neurons, connections;
                             time_value = time_value,
                             probability_value = probability_value,
                             save_path = save_path)
end

""" 5D анимация сети: эволюция во времени T и вероятности P """
function render_5d_animation(neurons::Vector{Neural5D}, connections::Vector{NamedTuple};
                             frames::Int = 60,
                             fps::Int = 24,
                             save_path::Union{String, Nothing} = nothing)

    anim = @animate for frame in 1:frames
        t = (frame - 1) / frames * 4π  # время эволюции 0..4π
        p = 0.5 + 0.5 * sin(t)         # вероятность колеблется
        render_5d_network(neurons, connections;
                          time_value = Float64(t),
                          probability_value = Float64(p))
    end

    if save_path !== nothing
        gif(anim, save_path; fps = fps)
        println("[FiveDVisualization] Animation saved to $save_path")
    end

    return anim
end

""" Экспорт 5D позиций в scatter-матрицу (все попарные комбинации измерений) """
function export_5d_scatter(neurons::Vector{Neural5D};
                           save_path::Union{String, Nothing} = nothing)

    dims = ["X", "Y", "Z", "T", "P"]
    data = [n.position for n in neurons]
    labels = [n.name for n in neurons]

    # Матрица 5x5 scatter plotов
    plots = Plots.Plot[]
    for i in 1:5
        for j in 1:5
            xi = [d[i] for d in data]
            yi = [d[j] for d in data]
            if i == j
                push!(plots, histogram(xi;
                                       label = dims[i],
                                       title = "$(dims[i]) distribution",
                                       xlabel = dims[i]))
            else
                push!(plots, scatter(xi, yi;
                                     label = labels,
                                     title = "$(dims[i]) vs $(dims[j])",
                                     xlabel = dims[i],
                                     ylabel = dims[j]))
            end
        end
    end

    result = plot(plots...;
                  layout = (5, 5),
                  size = (1200, 1200),
                  title = "5D AI Neural Space — Full Dimension Matrix",
                  legend = false)

    if save_path !== nothing
        savefig(result, save_path)
        println("[FiveDVisualization] Scatter matrix saved to $save_path")
    end

    return result
end

end # module FiveDVisualization
