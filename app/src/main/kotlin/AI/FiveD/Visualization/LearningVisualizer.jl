module LearningVisualizer

using Dates
using JSON3

struct DataStats
    total_samples::Int
    content_types::Dict{String, Int}
end

struct DataMetrics
    quality_score::Union{Float64, Nothing}
    diversity_score::Union{Float64, Nothing}
    completeness_score::Union{Float64, Nothing}
    consistency_score::Union{Float64, Nothing}
end

struct DataProcessing
    is_processed::Bool
    processing_duration_seconds::Union{Float64, Nothing}
    data_metrics::Union{DataMetrics, Nothing}
end

struct Prediction
    predicted_class::String
    confidence::Float64
end

struct SamplePrediction
    text::String
    prediction::Union{Prediction, Nothing}
    actual_class::Union{String, Nothing}
end

struct AnalysisDemo
    sample_predictions::Union{Vector{SamplePrediction}, Nothing}
end

struct DataReport
    timestamp::Int64
    data_stats::DataStats
    processing::DataProcessing
    analysis_demonstration::Union{AnalysisDemo, Nothing}
end

struct DataProgress
    timestamps::Vector{DateTime}
    sampleCounts::Vector{Int}
    contentTypeEvolution::Dict{String, Vector{Int}}
    metricsOverTime::Vector{Union{DataMetrics, Nothing}}
end

const WINDOW_WIDTH = 1400.0
const WINDOW_HEIGHT = 900.0
const CHART_HEIGHT = 300.0
const REPORT_FILE_PATTERN = r"^data_report_\d+\.json$"
const DATE_FORMATTER = dateformat"yyyy-mm-dd HH:MM:SS"
const DEFAULT_DATA_DIR = joinpath(pwd(), "AI", "ML")

struct DataVisualizer
    dataDir::String
end

DataVisualizer() = DataVisualizer(get(ENV, "DATA_DIR", DEFAULT_DATA_DIR))

function load_reports(v::DataVisualizer)::Vector{DataReport}
    if !isdir(v.dataDir)
        @error "Data directory not found: $(v.dataDir)"
        return DataReport[]
    end

    files = filter(f -> isfile(f) && occursin(REPORT_FILE_PATTERN, f), readdir(v.dataDir; join=true))
    sort!(files)

    reports = DataReport[]
    for file in files
        try
            data = JSON3.read(read(file, String), DataReport)
            push!(reports, data)
        catch e
            @error "Failed to load or parse report $file" exception = e
        end
    end

    return reports
end

function build_content_type_evolution(reports::Vector{DataReport})::Dict{String, Vector{Int}}
    all_types = Set{String}()
    for r in reports
        for k in keys(r.data_stats.content_types)
            push!(all_types, k)
        end
    end

    return Dict(
        ct => [get(r.data_stats.content_types, ct, 0) for r in reports]
        for ct in all_types
    )
end

function load_and_analyze_reports(v::DataVisualizer)::Union{DataProgress, Nothing}
    reports = load_reports(v)
    isempty(reports) && return nothing

    timestamps = [Dates.unix2datetime(r.timestamp / 1000) for r in reports]
    sample_counts = [r.data_stats.total_samples for r in reports]
    content_type_evolution = build_content_type_evolution(reports)
    metrics_over_time = [r.processing.data_metrics for r in reports]

    return DataProgress(timestamps, sample_counts, content_type_evolution, metrics_over_time)
end

function generate_data_report(v::DataVisualizer)::String
    reports = load_reports(v)
    isempty(reports) && return "No data reports available"

    latest = reports[end]
    progress = load_and_analyze_reports(v)

    io = IOBuffer()
    println(io, "AI DATA REPORT")
    println(io, "="^50)
    println(io)

    append_data_summary(io, latest, progress)
    println(io)
    append_data_statistics(io, latest, progress)
    println(io)
    append_data_metrics(io, latest)
    println(io)
    append_analysis_demo(io, latest)

    return String(take!(io))
end

function append_data_summary(io::IO, report::DataReport, progress::Union{DataProgress, Nothing})
    println(io, "DATA SUMMARY")
    println(io, "   Latest Processing: $(format_timestamp(report.timestamp))")
    println(io, "   Data Status: $(report.processing.is_processed ? "Processed" : "Not Processed")")
    if report.processing.processing_duration_seconds !== nothing
        println(io, "   Processing Duration: $(round(report.processing.processing_duration_seconds, digits=2)) seconds")
    end
    if progress !== nothing
        println(io, "   Total Processing Sessions: $(length(progress.timestamps))")
        println(io, "   Data Growth: $(first(progress.sampleCounts)) -> $(last(progress.sampleCounts)) samples")
    end
end

function append_data_statistics(io::IO, report::DataReport, progress::Union{DataProgress, Nothing})
    println(io, "DATA STATISTICS")
    println(io, "   Current Samples: $(report.data_stats.total_samples)")
    println(io, "   Content Types:")
    for (ct, count) in report.data_stats.content_types
        pct = (count / report.data_stats.total_samples) * 100
        println(io, "     - $ct: $count ($(round(pct, digits=1))%)")
    end
    if progress !== nothing
        println(io, "   Data Evolution:")
        for (ct, counts) in progress.contentTypeEvolution
            if !isempty(counts)
                println(io, "     - $ct: $(first(counts)) -> $(last(counts))")
            end
        end
    end
end

function append_data_metrics(io::IO, report::DataReport)
    println(io, "DATA QUALITY")
    m = report.processing.data_metrics
    if m === nothing
        println(io, "   No detailed metrics available")
        return
    end
    m.quality_score !== nothing && println(io, "   Quality Score: $(round(m.quality_score * 100, digits=2))%")
    m.diversity_score !== nothing && println(io, "   Diversity Score: $(round(m.diversity_score * 100, digits=2))%")
    m.completeness_score !== nothing && println(io, "   Completeness Score: $(round(m.completeness_score * 100, digits=2))%")
    m.consistency_score !== nothing && println(io, "   Consistency Score: $(round(m.consistency_score * 100, digits=2))%")
end

function append_analysis_demo(io::IO, report::DataReport)
    println(io, "ANALYSIS DEMONSTRATION")
    demo = report.analysis_demonstration
    predictions = demo === nothing ? nothing : demo.sample_predictions

    if predictions === nothing || isempty(predictions)
        println(io, "   No sample predictions available")
        return
    end

    for sp in predictions[1:min(5, end)]
        p = sp.prediction
        if p !== nothing
            level = p.confidence > 0.8 ? "HIGH" : (p.confidence > 0.5 ? "MEDIUM" : "LOW")
            println(io, "   [$level] '$(sp.text[1:min(50, end)])...'")
            println(io, "      -> $(p.predicted_class) (confidence: $(round(p.confidence * 100, digits=2))%)")
            if sp.actual_class !== nothing
                status = sp.actual_class == p.predicted_class ? "CORRECT" : "INCORRECT"
                println(io, "      Actual: $(sp.actual_class) [$status]")
            end
            println(io)
        end
    end

    if length(predictions) > 5
        println(io, "   ... and $(length(predictions) - 5) more predictions")
    end
end

format_timestamp(ts::Int64)::String =
    Dates.format(Dates.unix2datetime(ts / 1000), DATE_FORMATTER)

end # module LearningVisualizer