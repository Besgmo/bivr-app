package io.bivr.app.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

enum class OnboardingStep {
    Intro,
    Topic,
    Goals
}

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    var currentStep by remember { mutableStateOf(OnboardingStep.Intro) }
    // Whether the Intro step should restore on its language layer (true once the
    // user advanced past it) rather than the splash.
    var introAtLanguage by rememberSaveable { mutableStateOf(false) }
    // True when Topic is reached forward via the flag flight (gradient already
    // warm); false when reached by going back from the words step (needs morph).
    var topicPrewarmed by remember { mutableStateOf(false) }

    val availableTopics by viewModel.availableTopics.collectAsStateWithLifecycle()
    val alreadySelectedTopics by viewModel.selectedTopicsFlow.collectAsStateWithLifecycle()
    val currentWords by viewModel.dailyWordGoal.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.logOnboardingEvent("onboarding_started")
    }

    LaunchedEffect(currentStep) {
        viewModel.logOnboardingEvent("onboarding_step_${currentStep.name.lowercase()}")
    }

    fun navigateNext(nextStep: OnboardingStep) {
        currentStep = nextStep
    }

    fun navigateBack(prevStep: OnboardingStep) {
        currentStep = prevStep
    }

    // Intro owns its own back handling (language → splash); here we only handle
    // the later steps.
    BackHandler(enabled = currentStep != OnboardingStep.Intro) {
        when (currentStep) {
            OnboardingStep.Topic -> navigateBack(OnboardingStep.Intro)
            OnboardingStep.Goals -> navigateBack(OnboardingStep.Topic)
            else -> {}
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (currentStep) {
            OnboardingStep.Intro -> {
                IntroScene(
                    nativeLanguage = viewModel.currentNativeResolved(),
                    initialAtLanguage = introAtLanguage,
                    onReachedLanguage = { introAtLanguage = true },
                    onBackToSplash = { introAtLanguage = false },
                    onNext = { languageCode ->
                        viewModel.logOnboardingEvent("onboarding_language_selected", mapOf("language" to languageCode))
                        viewModel.setTargetLanguage(languageCode)
                        introAtLanguage = true
                        topicPrewarmed = true
                        navigateNext(OnboardingStep.Topic)
                    },
                )
            }
            OnboardingStep.Topic -> {
                TopicStep(
                    availableTopics = availableTopics,
                    alreadySelectedTopics = alreadySelectedTopics,
                    onTopicSelected = { slug -> viewModel.toggleTopic(slug) },
                    onNext = { navigateNext(OnboardingStep.Goals) },
                    onBack = { navigateBack(OnboardingStep.Intro) },
                    prewarmed = topicPrewarmed,
                )
            }
            OnboardingStep.Goals -> {
                GoalsStep(
                    currentWords = currentWords,
                    onWordsChange = { viewModel.setDailyWordGoal(it) },
                    onNext = {
                        viewModel.logOnboardingEvent("onboarding_completed")
                        onComplete()
                    },
                    onBack = {
                        topicPrewarmed = false  // back into Topic → morph green→warm again
                        navigateBack(OnboardingStep.Topic)
                    }
                )
            }
        }
    }
}
