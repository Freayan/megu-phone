package com.megu.phone.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy

/**
 * The same retry rules as the TV app (found in its bytecode):
 *  - every failed load is retried up to 6 times (ExoPlayer's default is 3);
 *  - after HTTP 429 or any 5xx the wait is a flat 500 ms;
 *  - every other failure keeps ExoPlayer's normal back-off.
 * A flaky host's occasional errors are absorbed here instead of becoming a playback error.
 */
@OptIn(UnstableApi::class)
class MeguRetryPolicy : DefaultLoadErrorHandlingPolicy() {

    override fun getMinimumLoadableRetryCount(dataType: Int): Int = 6

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val code = (loadErrorInfo.exception as? HttpDataSource.InvalidResponseCodeException)
            ?.responseCode
        if (code != null && (code == 429 || code in 500..599)) return 500L
        return super.getRetryDelayMsFor(loadErrorInfo)
    }
}
