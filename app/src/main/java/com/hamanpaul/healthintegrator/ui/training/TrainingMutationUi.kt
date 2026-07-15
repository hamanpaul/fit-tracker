package com.hamanpaul.healthintegrator.ui.training

import com.hamanpaul.healthintegrator.data.TrainingMutationResult

/**
 * Maps repository mutation outcomes to the single UI refresh boundary.
 *
 * Only a committed mutation may invalidate UI snapshots. Lifecycle and transport failures stay
 * generic so internal exception details are never surfaced to the user.
 */
fun <T> handleTrainingMutationResult(
    result: TrainingMutationResult<T>,
    onApplied: (T) -> Unit,
    onFeedback: (String) -> Unit,
) {
    when (result) {
        is TrainingMutationResult.Applied -> onApplied(result.value)
        TrainingMutationResult.NotFound -> onFeedback("找不到項目，請重新開啟後再試。")
        TrainingMutationResult.FinishedWorkout -> onFeedback("此訓練已結束，無法修改動作或組數。")
        is TrainingMutationResult.Failed -> onFeedback("操作失敗，請稍後再試。")
    }
}
