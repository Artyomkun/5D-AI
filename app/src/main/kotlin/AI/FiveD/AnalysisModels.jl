module AnalysisModels

using Dates

struct AnalysisResult
    text::String
    overallScore::Float64
    modelsUsed::Vector{String}
    sentiment::Union{SentimentAnalysis, Nothing}
    topic::Union{TopicAnalysis, Nothing}
    spam::Union{SpamAnalysis, Nothing}
    language::Union{LanguageAnalysis, Nothing}
    processingTime::Int64
    timestamp::String
    intent::Dict{String, Any}
    contentAnalysis::Dict{String, Any}
    nerAnalysis::Dict{String, Any}
    mlAnalysis::Dict{String, Any}
end

function AnalysisResult(
    ;
    text::String,
    overallScore::Float64,
    modelsUsed::Vector{String},
    sentiment::Union{SentimentAnalysis, Nothing} = nothing,
    topic::Union{TopicAnalysis, Nothing} = nothing,
    spam::Union{SpamAnalysis, Nothing} = nothing,
    language::Union{LanguageAnalysis, Nothing} = nothing,
    processingTime::Int64 = 0,
    timestamp::String = string(Dates.now()),
    intent::Dict{String, Any} = Dict{String, Any}(),
    contentAnalysis::Dict{String, Any} = Dict{String, Any}(),
    nerAnalysis::Dict{String, Any} = Dict{String, Any}(),
    mlAnalysis::Dict{String, Any} = Dict{String, Any}(),
)
    AnalysisResult(
        text,
        overallScore,
        modelsUsed,
        sentiment,
        topic,
        spam,
        language,
        processingTime,
        timestamp,
        intent,
        contentAnalysis,
        nerAnalysis,
        mlAnalysis,
    )
end

success(r::AnalysisResult)::Bool = r.overallScore > 0.1

struct SentimentAnalysis
    label::String
    confidence::Float64
    score::Float64
end

struct TopicAnalysis
    topic::String
    confidence::Float64
    keywords::Vector{String}
end

TopicAnalysis(topic::String, confidence::Float64) = TopicAnalysis(topic, confidence, String[])

struct SpamAnalysis
    isSpam::Bool
    probability::Float64
    confidence::Float64
end

struct LanguageAnalysis
    language::String
    confidence::Float64
end

end # module AnalysisModels
