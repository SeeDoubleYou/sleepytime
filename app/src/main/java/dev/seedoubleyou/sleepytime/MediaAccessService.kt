package dev.seedoubleyou.sleepytime

import android.service.notification.NotificationListenerService

/** Exists only because Android requires notification access before it shares other apps' media sessions. */
class MediaAccessService : NotificationListenerService()
