package com.example.rmflix.di

import android.content.Context
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.example.rmflix.data.local.LocalPreferenceStores
import com.example.rmflix.data.repository.LocalAccountRepository
import com.example.rmflix.data.repository.RemoteCharacterRepository
import com.example.rmflix.data.service.CharacterService
import com.example.rmflix.domain.repository.AccountRepository
import com.example.rmflix.domain.repository.AuthenticationRepository
import com.example.rmflix.domain.repository.CharacterRepository
import com.example.rmflix.domain.repository.ProfileRepository
import com.example.rmflix.network.configureHttpLogging
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.Strictness
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

@Qualifier
@Retention(AnnotationRetention.BINARY)
internal annotation class StorageIo

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DataModule {
    @Binds
    abstract fun bindAccountRepository(repository: LocalAccountRepository): AccountRepository

    @Binds
    abstract fun bindAuthenticationRepository(repository: LocalAccountRepository): AuthenticationRepository

    @Binds
    abstract fun bindProfileRepository(repository: LocalAccountRepository): ProfileRepository

    @Binds
    abstract fun bindCharacterRepository(repository: RemoteCharacterRepository): CharacterRepository

    companion object {
        @Provides
        @Singleton
        fun provideOkHttp(): OkHttpClient = OkHttpClient.Builder().configureHttpLogging().build()

        @Provides
        @Singleton
        fun provideGson(): Gson = GsonBuilder().setStrictness(Strictness.STRICT).create()

        @Provides
        @Singleton
        fun provideRetrofit(client: OkHttpClient, gson: Gson): Retrofit = Retrofit.Builder()
            .baseUrl("https://rickandmortyapi.com/api/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()

        @Provides
        @Singleton
        fun provideCharacterService(retrofit: Retrofit): CharacterService =
            retrofit.create(CharacterService::class.java)

        @Provides
        @Singleton
        fun provideImageLoader(@ApplicationContext context: Context, client: OkHttpClient): ImageLoader =
            ImageLoader.Builder(context)
                .components { add(OkHttpNetworkFetcherFactory(callFactory = { client })) }
                .build()

        @Provides
        @Singleton
        fun provideLocalPreferenceStores(@ApplicationContext context: Context): LocalPreferenceStores =
            LocalPreferenceStores(context)

        @Provides
        @StorageIo
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO
    }
}
