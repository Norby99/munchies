package com.munchies.user.infrastructure.adapter.inbound.web.controller

import com.munchies.commons.domain.port.ValidationException
import com.munchies.user.application.port.inbound.*
import com.munchies.user.application.port.inbound.GetUser.Companion.GetUserResult.Success
import com.munchies.user.domain.model.UserId
import com.munchies.user.domain.model.UserRole
import com.munchies.user.domain.model.exampleUser
import com.munchies.user.domain.model.update
import com.munchies.user.infrastructure.adapter.dto.UserDTO
import com.munchies.user.infrastructure.adapter.dto.factory.UserDTOFactory.toDTO
import com.munchies.user.infrastructure.adapter.inbound.request.*
import com.munchies.user.infrastructure.adapter.inbound.web.config.UserServices
import com.munchies.user.infrastructure.adapter.inbound.web.controller.exception.ConflictException
import com.munchies.user.infrastructure.adapter.inbound.web.controller.exception.NotFoundException
import com.munchies.user.infrastructure.adapter.inbound.web.controller.exception.UnauthorizedException
import com.munchies.user.infrastructure.adapter.inbound.web.controller.exception.UnexpectedException
import com.munchies.user.infrastructure.adapter.outbound.kafka.EmailConfirmationClient
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.micronaut.http.HttpStatus
import io.micronaut.http.annotation.Controller
import io.micronaut.serde.annotation.SerdeImport
import kotlin.reflect.full.findAnnotation
import kotlin.reflect.full.findAnnotations
import org.junit.jupiter.api.Test
import org.mockito.kotlin.*

class MicronautUserControllerTest {

  private val fakeServices = UserServices(
    getUser = mock(),
    registerUser = mock(),
    loginUser = mock(),
    updateUserPassword = mock(),
    updateUserInfo = mock(),
    deleteUser = mock(),
    verifyUserEmail = mock(),
  )

  private fun getController(
    services: UserServices = fakeServices,
    emailConfirmationKafkaClient: EmailConfirmationClient = mock(),
  ) = MicronautUserController(
    services = services,
    emailConfirmationKafkaClient = emailConfirmationKafkaClient,
  )

  private val validUser = exampleUser
  private val validUserDto = exampleUser.toDTO()

  @Test
  fun `controller is @Controller annotated`() {
    val controller = MicronautUserController::class
    controller.findAnnotation<Controller>() shouldNotBe null
  }

  @Test
  fun `controller should have @SerdeImport for DTOs`() {
    val controller = MicronautUserController::class
    val serdeImport = controller.findAnnotations<SerdeImport>()
    serdeImport shouldNotBe null
    serdeImport.shouldNotBeEmpty()
  }

  @Test
  fun `controller should respond NotFound for getUser not found`() {
    val userId = UserId("nonexistent")
    val userUseCase = mock<GetUser> {
      on { execute(userId) } doReturn GetUser.Companion.GetUserResult.NotFound
    }
    val controller = getController(fakeServices.copy(getUser = userUseCase))

    shouldThrow<NotFoundException> {
      val res = controller.getUser(userId.value)
      res.status shouldBe HttpStatus.NOT_FOUND
      res.body() shouldNotBe null
      verify(userUseCase).execute(userId)
    }
  }

  @Test
  fun `controller should return a correct user when getUser`() {
    val userId = UserId("very-real-id")
    val user = validUser.update(userId)
    val userUseCase = mock<GetUser> {
      on {
        execute(
          userId,
        )
      } doReturn Success(user)
    }

    val controller = getController(fakeServices.copy(getUser = userUseCase))

    val res = controller.getUser(userId.value)
    res.status shouldBe HttpStatus.OK
    res.body() shouldNotBe null
    res.body().result.id shouldBe userId.value
    verify(userUseCase).execute(userId)
  }

  @Test
  fun `controller should return ok when registerUser succeeds`() {
    val user = validUser.update("new-user-id")
    val userDTO = user.toDTO()
    val registerUseCase = mock<RegisterUser> {
      on { execute(any(), any()) } doReturn RegisterUser.Companion.RegisterUserResult.Success(user)
    }
    val controller = getController(
      fakeServices.copy(registerUser = registerUseCase),
    )

    val response = controller.registerUser(
      RegisterUserRequest(
        username = userDTO.username,
        email = userDTO.email,
        role = userDTO.role,
        hashedPassword = "hashed-password",
        saltValue = "salt-value",
      ),
    )

    response.status shouldBe HttpStatus.CREATED
  }

  @Test
  fun `controller should return conflict when registerUser reports user already registered`() {
    val userDTO = validUserDto
    val registerUseCase = mock<RegisterUser> {
      on {
        execute(any(), any())
      } doReturn RegisterUser.Companion.RegisterUserResult.UserIsAlreadyRegistered
    }
    val controller = getController(fakeServices.copy(registerUser = registerUseCase))

    shouldThrow<ConflictException> {
      val response = controller.registerUser(

        RegisterUserRequest(
          username = userDTO.username,
          email = userDTO.email,
          role = userDTO.role,
          hashedPassword = "hashed-password",
          saltValue = "salt-value",
        ),
      )

      response.status shouldBe HttpStatus.CONFLICT
    }
  }

  @Test
  fun `controller should return server error when registerUser fails`() {
    val userDTO = validUserDto
    val registerUseCase = mock<RegisterUser> {
      on {
        execute(any(), any())
      } doReturn RegisterUser.Companion.RegisterUserResult.Failure("persistence unavailable")
    }
    val controller = getController(fakeServices.copy(registerUser = registerUseCase))

    shouldThrow<UnexpectedException> {
      val response = controller.registerUser(
        RegisterUserRequest(
          username = userDTO.username,
          email = userDTO.email,
          role = userDTO.role,
          hashedPassword = "hashed-password",
          saltValue = "salt-value",
        ),
      )

      response.status shouldBe HttpStatus.INTERNAL_SERVER_ERROR
    }
  }

  @Test
  fun `controller should return ok when loginUser succeeds`() {
    val userDTO = validUserDto
    val loginUseCase = mock<LoginUser> {
      on { execute(userDTO.email, userDTO.username, "valid-password") } doReturn
        LoginUser.Companion.LoginResult.Success("login-success-id", UserRole.MANAGER)
    }
    val controller = getController(
      fakeServices.copy(loginUser = loginUseCase),
    )

    val response = controller
      .loginUser(LoginUserRequest(userDTO.email, userDTO.username, "valid-password"))

    response.status shouldBe HttpStatus.OK
    verify(loginUseCase).execute(userDTO.email, userDTO.username, "valid-password")
  }

  @Test
  fun `controller should return bad request when loginUser fails`() {
    val userDTO = validUserDto
    val loginUseCase = mock<LoginUser> {
      on { execute(userDTO.email, userDTO.username, "invalid-password") } doReturn
        LoginUser.Companion.LoginResult.Failure
    }
    val controller = getController(fakeServices.copy(loginUser = loginUseCase))

    shouldThrow<UnexpectedException> {
      val response = controller
        .loginUser(LoginUserRequest(userDTO.email, userDTO.username, "invalid-password"))

      response.status shouldBe HttpStatus.BAD_REQUEST
    }
  }

  @Test
  fun `controller should return unauthorized when loginUser is blocked`() {
    val userDTO = validUserDto
    val loginUseCase = mock<LoginUser> {
      on { execute(userDTO.email, userDTO.username, "blocked-password") } doReturn
        LoginUser.Companion.LoginResult.BlockedLogin
    }
    val controller = getController(fakeServices.copy(loginUser = loginUseCase))

    shouldThrow<UnauthorizedException> {
      val response = controller
        .loginUser(LoginUserRequest(userDTO.email, userDTO.username, "blocked-password"))
      response.status shouldBe HttpStatus.UNAUTHORIZED
      verify(loginUseCase).execute(userDTO.email, userDTO.username, "blocked-password")
    }
  }

  @Test
  fun `controller should return unauthorized when updateUserPassword user is locked`() {
    val userDTO = validUserDto
    val updatePasswordUseCase = mock<UpdateUserPassword> {
      on { execute(any(), any(), any(), any(), any()) } doReturn
        UpdateUserPassword.Companion.UpdateUserPasswordResult.LockedUser
    }
    val controller = getController(fakeServices.copy(updateUserPassword = updatePasswordUseCase))

    shouldThrow<UnauthorizedException> {
      val response = controller
        .updateUserPassword(
          UpdateUserPasswordRequest(
            userDTO.id,
            userDTO.username,
            userDTO.email,
            "old-password",
            "new-password",
          ),
        )

      response.status shouldBe HttpStatus.UNAUTHORIZED
      verify(updatePasswordUseCase)
        .execute(
          validUser.id.value,
          validUser.profile.username,
          validUser.profile.email.address,
          "old-password",
          "new-password",
        )
    }
  }

  @Test
  fun `controller should return not found when updateUserPassword user not found`() {
    val userDTO = validUserDto
    val updatePasswordUseCase = mock<UpdateUserPassword> {
      on { execute(any(), any(), any(), any(), any()) } doReturn
        UpdateUserPassword.Companion.UpdateUserPasswordResult.UserNotFound
    }
    val controller = getController(fakeServices.copy(updateUserPassword = updatePasswordUseCase))

    shouldThrow<NotFoundException> {
      val response = controller
        .updateUserPassword(
          UpdateUserPasswordRequest(
            userDTO.id,
            userDTO.username,
            userDTO.email,
            "old-password",
            "new-password",
          ),
        )
      response.status shouldBe HttpStatus.NOT_FOUND
      verify(updatePasswordUseCase)
        .execute(
          validUser.id.value,
          validUser.profile.username,
          validUser.profile.email.address,
          "old-password",
          "new-password",
        )
    }
  }

  @Test
  fun `controller should return ok when updateUserInfo succeeds`() {
    val userDTO = validUserDto
    val updateInfoUseCase = mock<UpdateUserInfo> {
      on { execute(any()) } doReturn UpdateUserInfo.Companion.UpdateUserInfoResult.Success
    }
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))

    val response = controller.updateUserInfo(UpdateUserInfoRequest(userDTO))

    response.status shouldBe HttpStatus.OK
    verify(updateInfoUseCase).execute(validUser)
  }

  @Test
  fun `controller should return conflict when updateUserInfo reports a taken email or username`() {
    val updateInfoUseCase = mock<UpdateUserInfo> {
      on { execute(any()) } doReturn UpdateUserInfo.Companion.UpdateUserInfoResult.AlreadyInUse
    }
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))

    shouldThrow<ConflictException> {
      controller.updateUserInfo(UpdateUserInfoRequest(validUserDto))
    }
  }

  @Test
  fun `controller should return not found when updateUserInfo user not found`() {
    val userDTO = validUserDto
    val updateInfoUseCase = mock<UpdateUserInfo> {
      on { execute(any()) } doReturn UpdateUserInfo.Companion.UpdateUserInfoResult.UserNotFound
    }
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))

    shouldThrow<NotFoundException> {
      val response = controller.updateUserInfo(UpdateUserInfoRequest(userDTO))
      response.status shouldBe HttpStatus.NOT_FOUND
      verify(updateInfoUseCase).execute(validUser)
    }
  }

  @Test
  fun `controller should return bad request when updateUserInfo user id is blank`() {
    val invalidUserDTO = UserDTO(
      "",
      username = validUser.profile.username,
      email = validUser.profile.email.address,
      role = validUser.profile.role.toString(),
    )
    val updateInfoUseCase = mock<UpdateUserInfo>()
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))

    shouldThrow<ValidationException> {
      val response = controller.updateUserInfo(UpdateUserInfoRequest(invalidUserDTO))
      response.status shouldBe HttpStatus.BAD_REQUEST
    }
  }

  @Test
  fun `controller should return bad request when updateUserInfo username is blank`() {
    val invalidUserDTO = UserDTO(
      validUser.id.value,
      username = "",
      email = validUser.profile.email.address,
      role = validUser.profile.role.toString(),
    )
    val updateInfoUseCase = mock<UpdateUserInfo>()
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))
    shouldThrow<ValidationException> {
      val response = controller.updateUserInfo(UpdateUserInfoRequest(invalidUserDTO))
      response.status shouldBe HttpStatus.BAD_REQUEST
    }
  }

  @Test
  fun `controller should return bad request when updateUserInfo email is blank`() {
    val invalidUserDTO = UserDTO(
      validUser.id.value,
      username = validUser.profile.username,
      email = "",
      role = validUser.profile.role.toString(),
    )
    val updateInfoUseCase = mock<UpdateUserInfo>()
    val controller = getController(fakeServices.copy(updateUserInfo = updateInfoUseCase))
    shouldThrow<ValidationException> {
      val response = controller.updateUserInfo(UpdateUserInfoRequest(invalidUserDTO))
      response.status shouldBe HttpStatus.BAD_REQUEST
    }
  }

  @Test
  fun `controller should return ok when deleteUser succeeds`() {
    val userId = UserId("delete-me-id")
    val user = exampleUser.update(userId)
    val deleteUseCase = mock<DeleteUser> {
      on {
        execute(userId)
      } doReturn DeleteUser.Companion.DeleteUserResult.Success(user)
    }

    val controller = getController(fakeServices.copy(deleteUser = deleteUseCase))

    val response = controller.deleteUser((userId.value))
    response.status shouldBe HttpStatus.OK
    verify(deleteUseCase).execute(userId)
  }

  @Test
  fun `controller should return not found when deleteUser user not found`() {
    val userId = UserId("nonexistent-id")
    val deleteUseCase = mock<DeleteUser> {
      on { execute(userId) } doReturn DeleteUser.Companion.DeleteUserResult.NotFound
    }
    val controller = getController(fakeServices.copy(deleteUser = deleteUseCase))

    shouldThrow<NotFoundException> {
      val response = controller.deleteUser((userId.value))
      response.status shouldBe HttpStatus.NOT_FOUND

      verify(deleteUseCase).execute(userId)
    }
  }

  private fun controllerVerifying(
    result: VerifyUserEmail.Companion.VerifyUserEmailResult,
    client: EmailConfirmationClient = mock(),
  ) = getController(
    fakeServices.copy(
      verifyUserEmail = mock { on { execute("user-id", "otk") } doReturn result },
    ),
    emailConfirmationKafkaClient = client,
  )

  @Test
  fun `controller should return not found when verify-email is invalid`() {
    val controller = controllerVerifying(
      VerifyUserEmail.Companion.VerifyUserEmailResult.InvalidRequest,
    )

    shouldThrow<NotFoundException> {
      controller.verifyEmail(VerifyEmailRequest("user-id", "otk"))
    }
  }

  @Test
  fun `controller should say that a new key was sent`() {
    val controller = controllerVerifying(
      VerifyUserEmail.Companion.VerifyUserEmailResult.KeyReissued,
    )

    shouldThrow<NotFoundException> {
      controller.verifyEmail(VerifyEmailRequest("user-id", "otk"))
    }.message shouldBe "This key is no longer valid: we sent a new one to your email address"
  }

  @Test
  fun `controller should notify when the email is confirmed`() {
    val client = mock<EmailConfirmationClient>()
    val controller = controllerVerifying(
      VerifyUserEmail.Companion.VerifyUserEmailResult.ConfirmedEmail,
      client,
    )

    val response = controller.verifyEmail(VerifyEmailRequest("user-id", "otk"))

    response.status shouldBe HttpStatus.OK
    verify(client).confirmEmail(any())
  }
}
