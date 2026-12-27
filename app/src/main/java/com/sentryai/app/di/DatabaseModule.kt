package com.sentryai.app.di

import android.content.Context
import androidx.room.Room
import com.sentryai.app.data.alerts.AndroidAlertNotifier
import com.sentryai.app.data.db.MIGRATION_1_2
import com.sentryai.app.data.db.SentryDatabase
import com.sentryai.app.data.history.RoomConversationRepository
import com.sentryai.app.data.history.RoomHistoryRepository
import com.sentryai.app.data.history.RoomTaughtRepository
import com.sentryai.app.data.speech.Speaker
import com.sentryai.app.domain.alerts.AlertNotifier
import com.sentryai.app.domain.alerts.Announcer
import com.sentryai.app.domain.history.ConversationRepository
import com.sentryai.app.domain.history.HistoryRepository
import com.sentryai.app.domain.teach.TaughtRepository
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

    @Binds
    abstract fun bindTaught(impl: RoomTaughtRepository): TaughtRepository

    @Binds
    abstract fun bindAnnouncer(impl: Speaker): Announcer

    companion object {
        @Provides
        @Singleton
        fun provideDatabase(@ApplicationContext context: Context): SentryDatabase =
            Room.databaseBuilder(context, SentryDatabase::class.java, "sentry.db")
                .addMigrations(MIGRATION_1_2)
                .build()

        @Provides
        fun provideHistoryDao(database: SentryDatabase) = database.historyDao()

        @Provides
        fun provideConversationDao(database: SentryDatabase) = database.conversationDao()

        @Provides
        fun provideTaughtDao(database: SentryDatabase) = database.taughtDao()
    }
}
