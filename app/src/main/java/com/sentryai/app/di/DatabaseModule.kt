package com.sentryai.app.di

import android.content.Context
import androidx.room.Room
import com.sentryai.app.data.alerts.AndroidAlertNotifier
import com.sentryai.app.data.db.SentryDatabase
import com.sentryai.app.data.history.RoomConversationRepository
import com.sentryai.app.data.history.RoomHistoryRepository
import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.history.ConversationRepository
import com.sentryai.app.domain.history.HistoryRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseModule {
    @Binds
    abstract fun bindHistory(impl: RoomHistoryRepository): HistoryRepository

    @Binds
    abstract fun bindConversation(impl: RoomConversationRepository): ConversationRepository

    @Binds
    abstract fun bindNotifier(impl: AndroidAlertNotifier): AlertNotifier

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): SentryDatabase =
            Room.databaseBuilder(context, SentryDatabase::class.java, "sentry.db").build()

        @Provides
        fun provideHistoryDao(database: SentryDatabase) = database.historyDao()

        @Provides
        fun provideConversationDao(database: SentryDatabase) = database.conversationDao()
    }
}
