module RenderUtils

using Base.Threads
using Base.Threads
using Dates

const material_cache = Dict{String, String}()
const material_cache_lock = ReentrantLock()

function get_material(color_hex::String)::String
    lock(material_cache_lock) do
        if !haskey(material_cache, color_hex)
            material_cache[color_hex] = color_hex
        end
        return material_cache[color_hex]
    end
end

function clear_material_cache!()
    lock(material_cache_lock) do
        empty!(material_cache)
    end
end

function material_cache_size()::Int
    lock(material_cache_lock) do
        return length(material_cache)
    end
end

const updaters = Dict{Int, Function}()
const updaters_lock = ReentrantLock()
const updater_id_counter = Ref(0)

const animation_running = Ref(false)
const animation_start_time = Ref(0)
const frame_counter = Ref(0)
const last_fps_time = Ref(0)
const current_fps = Ref(0.0)

function register!(updater::Function)::Int
    id = 0
    lock(updaters_lock) do
        updater_id_counter[] += 1
        id = updater_id_counter[]
        updaters[id] = updater
    end
    return id
end

function unregister!(id::Int)
    lock(updaters_lock) do
        delete!(updaters, id)
    end
end

function unregister!(updater::Function)
    lock(updaters_lock) do
        for (id, u) in updaters
            if u === updater
                delete!(updaters, id)
                break
            end
        end
    end
end

function clear_updaters!()
    lock(updaters_lock) do
        empty!(updaters)
    end
end

function updaters_count()::Int
    lock(updaters_lock) do
        return length(updaters)
    end
end

function start!()
    if animation_running[]
        return
    end
    animation_running[] = true
    animation_start_time[] = time_ns() ÷ 1_000_000
    frame_counter[] = 0
    last_fps_time[] = animation_start_time[]
    println("[AnimationController] started")
end

function stop!()
    if !animation_running[]
        return
    end
    animation_running[] = false
    lock(updaters_lock) do
        empty!(updaters)
    end
    println("[AnimationController] stopped, uptime=$(uptime_ms())ms, total_frames=$(frame_counter[])")
end

function is_running()::Bool
    return animation_running[]
end

function uptime_ms()::Int64
    animation_running[] || return 0
    return time_ns() ÷ 1_000_000 - animation_start_time[]
end

function step!(now::Int64)
    animation_running[] || return

    snapshot = lock(updaters_lock) do
        collect(values(updaters))
    end

    for u in snapshot
        try
            u()
        catch e
            @warn "Animation updater error" exception = e
        end
    end

    frame_counter[] += 1
    update_fps!(now)
end

function step!()
    step!(time_ns() ÷ 1_000_000)
end

function update_fps!(now::Int64)
    elapsed = now - last_fps_time[]
    if elapsed >= 1000
        current_fps[] = frame_counter[] * 1000.0 / elapsed
        frame_counter[] = 0
        last_fps_time[] = now
    end
end

function get_fps()::Float64
    return current_fps[]
end

function stats()::Dict{String, Any}
    return Dict{String, Any}(
        "running" => animation_running[],
        "updaters" => updaters_count(),
        "fps" => current_fps[],
        "uptime_ms" => uptime_ms(),
        "material_cache_size" => material_cache_size(),
    )
end

end # module RenderUtils
