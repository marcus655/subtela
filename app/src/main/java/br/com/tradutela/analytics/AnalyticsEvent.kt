package br.com.tradutela.analytics

enum class AnalyticsEvent(val key: String) {
    OnboardingAccepted("onboarding_accepted"),
    OverlayPermissionGranted("overlay_permission_granted"),
    NotificationPermissionGranted("notification_permission_granted"),
    CapturePermissionGranted("capture_permission_granted"),
    SessionStarted("session_started"),
    SessionStopped("session_stopped"),
    OneShotTranslation("one_shot_translation"),
    ContinuousModeEnabled("continuous_enabled"),
    ContinuousModeDisabled("continuous_disabled"),
    ModelDownloadRequested("model_download_requested"),
    ModelRemoved("model_removed"),
    PaywallViewed("paywall_viewed"),
    PurchaseLaunched("purchase_launched"),
    PurchaseCompleted("purchase_completed"),
    PurchaseRestored("purchase_restored"),
    BillingUnavailable("billing_unavailable"),
    TranslationError("translation_error"),
    QuickTranslationTest("quick_translation_test"),
}
