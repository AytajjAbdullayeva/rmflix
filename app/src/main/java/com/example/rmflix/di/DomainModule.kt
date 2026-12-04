package com.example.rmflix.di

import com.example.rmflix.domain.interactor.BrowseCharacters
import com.example.rmflix.domain.interactor.BrowseCharactersImpl
import com.example.rmflix.domain.interactor.CheckSession
import com.example.rmflix.domain.interactor.CheckSessionImpl
import com.example.rmflix.domain.interactor.GetProfile
import com.example.rmflix.domain.interactor.GetProfileImpl
import com.example.rmflix.domain.interactor.LogIn
import com.example.rmflix.domain.interactor.LogInImpl
import com.example.rmflix.domain.interactor.LogOut
import com.example.rmflix.domain.interactor.LogOutImpl
import com.example.rmflix.domain.interactor.RegisterAccount
import com.example.rmflix.domain.interactor.RegisterAccountImpl
import com.example.rmflix.domain.interactor.SaveProfilePhoto
import com.example.rmflix.domain.interactor.SaveProfilePhotoImpl
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class DomainModule {
    @Binds
    abstract fun bindBrowseCharacters(interactor: BrowseCharactersImpl): BrowseCharacters

    @Binds
    abstract fun bindGetProfile(interactor: GetProfileImpl): GetProfile

    @Binds
    abstract fun bindSaveProfilePhoto(interactor: SaveProfilePhotoImpl): SaveProfilePhoto

    @Binds
    abstract fun bindLogOut(interactor: LogOutImpl): LogOut

    @Binds
    abstract fun bindCheckSession(interactor: CheckSessionImpl): CheckSession

    @Binds
    abstract fun bindLogIn(interactor: LogInImpl): LogIn

    @Binds
    abstract fun bindRegisterAccount(interactor: RegisterAccountImpl): RegisterAccount
}
