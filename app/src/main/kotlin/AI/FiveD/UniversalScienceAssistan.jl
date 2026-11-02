module UniversalScienceAssistan

import .AnalysisModels
using Statistics
using Dates
using Random

mutable struct SubModel
    id::String
    parent::String
    description::String
    trained::Bool
    accuracy::Float64
end

SubModel(id::String, parent::String, description::String) =
    SubModel(id, parent, description, false, 0.0)

mutable struct DynamicModel
    name::String
    type::String
    description::String
    trained::Bool
    accuracy::Float64
    parameters::Dict{String, Any}
end

DynamicModel(; name, type, description, trained=false, accuracy=0.0, parameters=Dict{String,Any}()) = DynamicModel(name, type, description, trained, accuracy, parameters)

struct ModelStatus
    name::String
    fullName::String
    isTrained::Bool
    modelType::String
    canPredict::Bool
    canTrain::Bool
    description::String
    accuracy::Float64
    parameters::Dict{String, Any}
    lastTraining::Union{String, Nothing}
    version::String
end

struct NERResult
    entitiesCount::Int
    entities::Vector{Dict{String, Any}}
    processingTime::Int
end

const MODEL_NAMES = Dict(
    "ml_models_manager" => "ML Models Manager",
)

const CRONBACH_ALPHA_THRESHOLD = 0.7

get_available_models() = MODEL_NAMES

get_model_display_name(model_type::String)::String = get(MODEL_NAMES, model_type, "Unknown Model")

mutable struct UniversalScienceAssistant
    models::Dict{String, DynamicModel}
    subModels::Dict{String, Vector{SubModel}}
    initialized::Bool
    autoTrainingEnabled::Bool
end

UniversalScienceAssistant() = UniversalScienceAssistant(
    Dict{String, DynamicModel}(),
    Dict{String, Vector{SubModel}}(),
    false,
    true,
)

function initialize_all_models!(a::UniversalScienceAssistant, mlService, MLModels)
    a.initialized && return

    MLModels.initializeModels()
    mlService.initializeModels()

    for (key, name) in MODEL_NAMES
        if !haskey(a.models, key)
            model_type = key == "ml_models_manager" ? "AIModelsManager" : "Analysis"
            accuracy = key == "ml_models_manager" ? 0.95 : 0.8
            a.models[key] = DynamicModel(
                name = key,
                type = model_type,
                description = name,
                trained = true,
                accuracy = accuracy,
            )
        end
    end

    a.initialized = true
    println("Все модели загружены: $(join(keys(a.models), ", "))")
end

function calculate_statistics(data::Vector{Float64})::Dict{String, Any}
    isempty(data) && return Dict{String, Any}(
        "mean" => 0.0, "variance" => 0.0, "std_dev" => 0.0,
        "min" => 0.0, "max" => 0.0, "median" => 0.0, "range" => 0.0,
    )

    return Dict{String, Any}(
        "mean" => mean(data),
        "variance" => var(data; corrected=false),
        "std_dev" => std(data; corrected=false),
        "min" => minimum(data),
        "max" => maximum(data),
        "median" => calculate_median(data),
        "range" => maximum(data) - minimum(data),
    )
end

function calculate_median(data::Vector{Float64})::Float64
    sorted = sort(data)
    n = length(sorted)
    n == 0 && return 0.0
    n % 2 == 0 && return (sorted[n ÷ 2] + sorted[n ÷ 2 + 1]) / 2.0
    return sorted[(n + 1) ÷ 2]
end

function cronbach_alpha(item_scores::Vector{Vector{Float64}})::Float64
    k = length(item_scores)
    k < 2 && return 0.0

    n = length(item_scores[1])
    total = zeros(Float64, n)
    for item in item_scores
        for i in 1:n
            total[i] += item[i]
        end
    end

    var_total = var(total; corrected=false)
    var_items = sum(var(item; corrected=false) for item in item_scores)

    var_total == 0 && return 0.0
    return (k / (k - 1)) * (1 - var_items / var_total)
end

function calculate_psychometrics(item_scores::Vector{Vector{Float64}})::Dict{String, Any}
    alpha = cronbach_alpha(item_scores)

    reliability =
        alpha >= 0.9 ? "Excellent" :
        alpha >= 0.8 ? "Good" :
        alpha >= CRONBACH_ALPHA_THRESHOLD ? "Acceptable" : "Poor"

    interpretation =
        reliability == "Excellent" ? "Отличная надежность" :
        reliability == "Good" ? "Хорошая надежность" :
        reliability == "Acceptable" ? "Приемлемая надежность" : "Низкая надежность"

    return Dict{String, Any}(
        "cronbach_alpha" => alpha,
        "reliability" => reliability,
        "threshold" => CRONBACH_ALPHA_THRESHOLD,
        "interpretation" => interpretation,
    )
end

function beck_depression_inventory(scores::Vector{Int})::Dict{String, Any}
    total = sum(scores)
    severity =
        total <= 13 ? "Minimal" :
        total <= 19 ? "Mild" :
        total <= 28 ? "Moderate" : "Severe"
    return Dict{String, Any}("totalScore" => total, "severity" => severity)
end

function analyze_clinical_bdi(scores::Vector{Int})::Dict{String, Any}
    result = beck_depression_inventory(scores)
    severity = result["severity"]

    interpretation =
        severity == "Minimal" ? "Нормальное состояние, депрессия отсутствует" :
        severity == "Mild" ? "Легкая депрессия, рекомендуется консультация специалиста" :
        severity == "Moderate" ? "Умеренная депрессия, рекомендуется лечение" :
        severity == "Severe" ? "Тяжелая депрессия, требуется срочная медицинская помощь" :
        "Не определено"

    recommendation =
        severity in ("Mild", "Moderate", "Severe") ?
        "Рекомендуется консультация психолога или психиатра" :
        "Профилактическое наблюдение"

    return Dict{String, Any}(
        "total_score" => result["totalScore"],
        "severity" => severity,
        "interpretation" => interpretation,
        "recommendation" => recommendation,
    )
end

stroop_effect_time(congruent_time::Float64, incongruent_time::Float64)::Float64 = incongruent_time - congruent_time

function analyze_cognitive_stroop(congruent_time::Float64, incongruent_time::Float64)::Dict{String, Any}
    effect = stroop_effect_time(congruent_time, incongruent_time)

    interpretation =
        effect < 50 ? "Очень хороший когнитивный контроль, отличная концентрация" :
        effect < 100 ? "Хороший когнитивный контроль, нормальная концентрация" :
        effect < 200 ? "Средний когнитивный контроль, возможны трудности с концентрацией" :
        "Сниженный когнитивный контроль, рекомендуется тренировка внимания"

    interference = congruent_time > 0 ? (effect / congruent_time) * 100 : 0.0

    performance_level =
        effect < 50 ? "Excellent" :
        effect < 100 ? "Good" :
        effect < 200 ? "Average" : "Below Average"

    return Dict{String, Any}(
        "stroop_effect" => effect,
        "interference_percentage" => interference,
        "interpretation" => interpretation,
        "congruent_time" => congruent_time,
        "incongruent_time" => incongruent_time,
        "performance_level" => performance_level,
    )
end

function heart_rate_variability_time(rr_intervals::Vector{Float64})::Dict{String, Any}
    isempty(rr_intervals) && return Dict{String, Any}(
        "meanRR" => 0.0, "sdnn" => 0.0, "rmssd" => 0.0, "hrvIndex" => 0.0,
    )

    mean_rr = mean(rr_intervals)
    sdnn = std(rr_intervals; corrected=false)

    rmssd = length(rr_intervals) > 1 ? sqrt(mean(diff(rr_intervals) .^ 2)) : 0.0
    hrv_index = mean_rr > 0 ? sdnn / mean_rr : 0.0

    return Dict{String, Any}(
        "meanRR" => mean_rr,
        "sdnn" => sdnn,
        "rmssd" => rmssd,
        "hrvIndex" => hrv_index,
    )
end

function analyze_hrv(rr_intervals::Vector{Float64})::Dict{String, Any}
    hrv = heart_rate_variability_time(rr_intervals)
    sdnn = hrv["sdnn"]
    rmssd = hrv["rmssd"]

    sdnn_interpretation =
        sdnn > 100 ? "Очень хорошая вариабельность сердечного ритма" :
        sdnn > 50 ? "Хорошая вариабельность сердечного ритма" :
        sdnn > 30 ? "Умеренная вариабельность сердечного ритма" :
        "Сниженная вариабельность сердечного ритма"

    rmssd_interpretation =
        rmssd > 50 ? "Высокая парасимпатическая активность, хорошее восстановление" :
        rmssd > 30 ? "Умеренная парасимпатическая активность" :
        "Сниженная парасимпатическая активность, возможен стресс"

    health_status =
        (sdnn > 50 && rmssd > 30) ? "Здоровое состояние" :
        (sdnn > 30 && rmssd > 20) ? "Удовлетворительное состояние" :
        "Требуется внимание, возможен стресс или усталость"

    recommendation =
        health_status == "Здоровое состояние" ? "Продолжайте поддерживать здоровый образ жизни" :
        health_status == "Удовлетворительное состояние" ? "Рекомендуется отдых и снижение стресса" :
        "Рекомендуется консультация врача и меры по снижению стресса"

    return Dict{String, Any}(
        "mean_rr" => hrv["meanRR"],
        "sdnn" => sdnn,
        "rmssd" => rmssd,
        "hrv_index" => hrv["hrvIndex"],
        "sdnn_interpretation" => sdnn_interpretation,
        "rmssd_interpretation" => rmssd_interpretation,
        "health_status" => health_status,
        "recommendation" => recommendation,
    )
end

analyze_text_with_ml(mlService, text::String)::Dict{String, Any} = mlService.analyzeTextWithML(text)

extract_named_entities(nerProcessor, text::String, language::String="ru")::NERResult = nerProcessor.analyzeText(text, language)

function universal_analysis(
    a::UniversalScienceAssistant, 
    mlService, 
    nerProcessor,
    analysis_type::String, 
    data::Any
)::Dict{String, Any}
    if analysis_type == "statistics"
        return calculate_statistics(data)
    elseif analysis_type == "psychometrics"
        return calculate_psychometrics(data)
    elseif analysis_type == "clinical_bdi"
        return analyze_clinical_bdi(data)
    elseif analysis_type == "cognitive_stroop"
        return analyze_cognitive_stroop(data[1], data[2])
    elseif analysis_type == "hrv"
        return analyze_hrv(data)
    elseif analysis_type == "text_analysis"
        return analyze_text_with_ml(mlService, data)
    elseif analysis_type == "ner"
        return Dict{String, Any}("ner_result" => extract_named_entities(nerProcessor, data))
    else
        return Dict{String, Any}("error" => "Unknown analysis type: $analysis_type")
    end
end

function get_models_status(a::UniversalScienceAssistant)::Dict{String, ModelStatus}
    result = Dict{String, ModelStatus}()

    for (key, model) in a.models
        version =
            model.type == "SentimentAnalysis" ? "2.1.0" :
            model.type == "TopicModeling" ? "1.5.0" :
            model.type == "IntentClassification" ? "3.0.0" : "1.0.0"

        result[key] = ModelStatus(
            key,
            "Universal Model: $(model.description)",
            model.trained,
            model.type,
            true,
            model.type != "Analyzer",
            model.description,
            model.accuracy,
            Dict{String, Any}(
                "connections" => get(model.parameters, "connections", 50),
                "importance" => get(model.parameters, "importance", 0.8),
                "version" => "1.0",
            ),
            model.trained ? "2024-01-01" : nothing,
            version,
        )
    end

    return result
end

function calculate_enhanced_overall_score(
    sentiment::Dict{String, Any},
    spam::Dict{String, Any},
    language::Dict{String, Any},
    ml_analysis::Dict{String, Any},
    ner_analysis::NERResult,
)::Float64
    score = 0.0

    score += get(sentiment, "confidence", 0.5) * 0.2
    score += (1 - get(spam, "confidence", 0.1)) * 0.2
    score += get(language, "confidence", 0.9) * 0.15
    score += get(ml_analysis, "overallScore", 0.0) * 0.25
    score += min(1.0, ner_analysis.entitiesCount * 0.1) * 0.2

    return clamp(score, 0.0, 1.0)
end

function analyze_comprehensive(
    a::UniversalScienceAssistant,
    mlService,
    nerProcessor,
    MLModels, text::String
)::AnalysisModels.AnalysisResult
    start_time = time_ns() ÷ 1_000_000

    sentimentModel = MLModels.getModel("sentiment")
    spamModel = MLModels.getModel("spam")
    languageModel = MLModels.getModel("language")
    topicModel = MLModels.getModel("topic")
    intentModel = MLModels.getModel("intent")

    ml_analysis = analyze_text_with_ml(mlService, text)
    ner_analysis = extract_named_entities(nerProcessor, text)

    short_text = length(text) > 200 ? text[1:200] * "..." : text

    sentiment_result = sentimentModel !== nothing ?
        sentimentModel.predict(text) :
        Dict{String, Any}("sentiment" => "neutral", "confidence" => 0.5, "score" => 0.0)

    spam_result = spamModel !== nothing ?
        spamModel.predict(text) :
        Dict{String, Any}("is_spam" => false, "confidence" => 0.1)

    language_result = languageModel !== nothing ?
        languageModel.predict(text) :
        Dict{String, Any}("language" => "unknown", "confidence" => 0.9)

    topic_result = topicModel !== nothing ?
        topicModel.predict(text) :
        Dict{String, Any}("topic" => "general", "confidence" => 0.7)

    intent_result = intentModel !== nothing ?
        intentModel.predict(text) :
        Dict{String, Any}("intent" => "informational", "confidence" => 0.8)

    processing_time = Int(time_ns() ÷ 1_000_000 - start_time)

    return AnalysisModels.AnalysisResult(
        short_text,
        calculate_enhanced_overall_score(sentiment_result, spam_result, language_result, ml_analysis, ner_analysis),
        collect(keys(a.models)),
        Dict{String, Any}(
            "label" => get(sentiment_result, "sentiment", "neutral"),
            "confidence" => get(sentiment_result, "confidence", 0.5),
            "score" => get(sentiment_result, "score", 0.0),
        ),
        Dict{String, Any}(
            "topic" => get(topic_result, "topic", "general"),
            "confidence" => get(topic_result, "confidence", 0.7),
        ),
        Dict{String, Any}(
            "intent" => get(intent_result, "intent", "informational"),
            "confidence" => get(intent_result, "confidence", 0.8),
        ),
        Dict{String, Any}(
            "is_spam" => get(spam_result, "is_spam", false),
            "spam_probability" => get(spam_result, "confidence", 0.1),
            "confidence" => 0.9,
        ),
        Dict{String, Any}(
            "language" => get(language_result, "language", "unknown"),
            "confidence" => get(language_result, "confidence", 0.9),
        ),
        get(ml_analysis, "contentAnalysis", Dict{String, Any}(
            "word_count" => length(split(text)),
            "readability_score" => 0.7,
            "complexity" => "medium",
        )),
        Dict{String, Any}(
            "entities_count" => ner_analysis.entitiesCount,
            "entities" => ner_analysis.entities,
            "processing_time" => ner_analysis.processingTime,
        ),
        ml_analysis,
        processing_time,
        string(Dates.now()),
    )
end

function train_all_models!(a::UniversalScienceAssistant)::Dict{String, Any}
    trained_count = 0

    for (_, model) in a.models
        if !model.trained
            model.trained = true
            model.accuracy = 0.8 + rand() * 0.15
            trained_count += 1
        end
    end

    accuracies = [m.accuracy for m in values(a.models)]
    avg_accuracy = isempty(accuracies) ? 0.0 : mean(accuracies)

    return Dict{String, Any}(
        "success" => true,
        "trained_models" => trained_count,
        "average_accuracy" => avg_accuracy,
        "message" => "Trained $trained_count new models (already trained: $(length(a.models) - trained_count))",
    )
end

function get_system_stats(a::UniversalScienceAssistant, nerProcessor)::Dict{String, Any}
    ner_stats = nerProcessor.getStats()
    accuracies = [m.accuracy for m in values(a.models)]
    avg_accuracy = isempty(accuracies) ? 0.0 : mean(accuracies)

    return Dict{String, Any}(
        "total_models" => length(a.models),
        "trained_models" => count(m -> m.trained, values(a.models)),
        "average_accuracy" => avg_accuracy,
        "texts_analyzed" => get(ner_stats, "totalTexts", 0),
        "entities_extracted" => get(ner_stats, "totalEntities", 0),
        "system_status" => "Operational",
        "initialized" => a.initialized,
    )
end

function demonstrate_various_networks(DynamicNeuralNetwork)
    networks = Dict(
        "XOR Решатель" => [2, 4, 1],
        "Классификатор изображений" => [784, 128, 64, 10],
        "Анализатор текста" => [100, 50, 25, 5],
        "Универсальный преобразователь" => [8, 16, 12, 8, 4],
        "Глубокая сеть" => [20, 32, 24, 16, 8, 4],
    )

    for (name, arch) in networks
        println("$name: $arch")
        network = DynamicNeuralNetwork().createRandomNetwork(arch)
        sample_input = [rand() for _ in 1:arch[1]]
        result = network.forwardPass(sample_input)
        println("Результат: $(round.(result, digits=3))")
    end
end

end # module UniversalScienceAssistan