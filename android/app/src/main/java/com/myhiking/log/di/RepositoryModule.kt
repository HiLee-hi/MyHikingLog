package com.myhiking.log.di

import com.myhiking.log.data.local.photo.FileSummitPhotoStore
import com.myhiking.log.data.local.photo.SummitPhotoStore
import com.myhiking.log.data.repository.AuthRepositoryImpl
import com.myhiking.log.data.repository.MountainLocationRepositoryImpl
import com.myhiking.log.data.repository.MountainRepositoryImpl
import com.myhiking.log.data.repository.SummitRecordRepositoryImpl
import com.myhiking.log.data.remote.supabase.SummitPhotoRemote
import com.myhiking.log.data.remote.supabase.SummitRecordRemote
import com.myhiking.log.data.remote.supabase.SupabaseSummitPhotoRemote
import com.myhiking.log.data.remote.supabase.SupabaseSummitRecordRemote
import com.myhiking.log.data.sync.SummitSyncScheduler
import com.myhiking.log.data.sync.WorkManagerSummitSyncScheduler
import com.myhiking.log.domain.repository.AuthRepository
import com.myhiking.log.domain.repository.MountainLocationRepository
import com.myhiking.log.domain.repository.MountainRepository
import com.myhiking.log.domain.repository.SummitRecordRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindMountainRepository(impl: MountainRepositoryImpl): MountainRepository

    @Binds
    @Singleton
    abstract fun bindMountainLocationRepository(impl: MountainLocationRepositoryImpl): MountainLocationRepository

    @Binds
    @Singleton
    abstract fun bindSummitRecordRepository(impl: SummitRecordRepositoryImpl): SummitRecordRepository

    @Binds
    abstract fun bindSummitRecordRemote(impl: SupabaseSummitRecordRemote): SummitRecordRemote

    @Binds
    abstract fun bindSummitPhotoRemote(impl: SupabaseSummitPhotoRemote): SummitPhotoRemote

    @Binds
    abstract fun bindSummitPhotoStore(impl: FileSummitPhotoStore): SummitPhotoStore

    @Binds
    abstract fun bindSummitSyncScheduler(impl: WorkManagerSummitSyncScheduler): SummitSyncScheduler
}
