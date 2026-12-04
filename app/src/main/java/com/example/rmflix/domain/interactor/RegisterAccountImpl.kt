package com.example.rmflix.domain.interactor

import com.example.rmflix.domain.model.NewAccountDomainModel
import com.example.rmflix.domain.model.RegistrationFieldDomainModel
import com.example.rmflix.domain.model.RegistrationInputDomainModel
import com.example.rmflix.domain.model.RegistrationResultDomainModel
import com.example.rmflix.domain.repository.AccountRepository
import com.example.rmflix.domain.validation.MAX_AGE_DIGITS
import com.example.rmflix.domain.validation.isValidEmail
import javax.inject.Inject

internal class RegisterAccountImpl @Inject constructor(
    private val repository: AccountRepository
) : RegisterAccount {
    override suspend fun invoke(input: RegistrationInputDomainModel): RegistrationResultDomainModel {
        val name = input.name.trim()
        val surname = input.surname.trim()
        val email = input.email.trim()
        val age = input.age.takeIf { it.length <= MAX_AGE_DIGITS && it.all { char -> char in '0'..'9' } }
            ?.toIntOrNull()?.takeIf { it > 0 }
        val errors = buildSet {
            if (name.isEmpty()) add(RegistrationFieldDomainModel.Name)
            if (surname.isEmpty()) add(RegistrationFieldDomainModel.Surname)
            if (age == null) add(RegistrationFieldDomainModel.Age)
            if (!email.isValidEmail()) add(RegistrationFieldDomainModel.Email)
            if (input.password.isBlank() || input.password.codePointCount(0, input.password.length) < 8) {
                add(RegistrationFieldDomainModel.Password)
            }
        }
        if (errors.isNotEmpty()) return RegistrationResultDomainModel.Invalid(errors)
        val account = NewAccountDomainModel(name, surname, requireNotNull(age), email, input.password)
        return RegistrationResultDomainModel.Finished(repository.createAccount(account))
    }
}
