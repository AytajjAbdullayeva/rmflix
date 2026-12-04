package com.example.rmflix.di

import com.example.rmflix.presentation.reducer.HomeReducer
import com.example.rmflix.presentation.reducer.LoginReducer
import com.example.rmflix.presentation.reducer.ProfileReducer
import com.example.rmflix.presentation.reducer.RegistrationReducer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ViewModelComponent

@Module
@InstallIn(ViewModelComponent::class)
internal object PresentationModule {
    @Provides
    fun provideHomeReducer(): HomeReducer = HomeReducer()

    @Provides
    fun provideProfileReducer(): ProfileReducer = ProfileReducer()

    @Provides
    fun provideLoginReducer(): LoginReducer = LoginReducer()

    @Provides
    fun provideRegistrationReducer(): RegistrationReducer = RegistrationReducer()
}
