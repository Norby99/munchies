package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.application.MenuService
import com.munchies.restaurant.application.usecase.menu.CreateMenuResult
import com.munchies.restaurant.application.usecase.menu.DeleteMenuResult
import com.munchies.restaurant.application.usecase.menu.GetMenuCommand
import com.munchies.restaurant.application.usecase.menu.GetMenuResult
import com.munchies.restaurant.application.usecase.menu.GetRestaurantMenusCommand
import com.munchies.restaurant.application.usecase.menu.GetRestaurantMenusResult
import com.munchies.restaurant.application.usecase.menu.UpdateMenuResult
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.NotFoundException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.UnauthorizedException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ValidationException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.*
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.CreateMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.CreateMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.DeleteMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.DeleteMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.UpdateMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.UpdateMenuResponse
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Delete
import io.micronaut.http.annotation.Get
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Put
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse

@Controller("/restaurant/{restaurantId}/menus")
class MenuController(private val menuService: MenuService) {

  @Post
  @Operation(
    summary = "Create a menu",
    description = "Adds a menu to a restaurant.",
  )
  @ApiResponse(responseCode = "201", description = "Menu created")
  @ApiResponse(responseCode = "401", description = "The caller is not allowed to create the menu")
  @ApiResponse(responseCode = "404", description = "Restaurant not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun createMenu(
    @PathVariable restaurantId: String,
    @Body request: CreateMenuRequest,
  ): HttpResponse<CreateMenuResponse> {
    val command = request.toCommand(restaurantId)
    return when (val result = menuService.createMenu(command)) {
      is CreateMenuResult.Success -> HttpResponse.created(result.toResponse())
      is CreateMenuResult.RestaurantNotFound -> throw NotFoundException("Restaurant not found")
      is CreateMenuResult.Unauthorized -> throw UnauthorizedException("Unauthorized to create menu")
      is CreateMenuResult.InvalidMenu -> throw ValidationException(result.error)
    }
  }

  @Get("/{menuId}")
  @Operation(
    summary = "Get menu by id",
    description = "Retrieves a menu with its categories and items.",
  )
  @ApiResponse(responseCode = "200", description = "Menu found")
  @ApiResponse(responseCode = "404", description = "Menu not found")
  suspend fun getMenu(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
  ): HttpResponse<GetMenuResponse> {
    val command = GetMenuCommand(restaurantId, menuId)
    return when (val result = menuService.getMenu(command)) {
      is GetMenuResult.Success -> HttpResponse.ok(result.toResponse())
      is GetMenuResult.MenuNotFound -> throw NotFoundException("Menu not found")
    }
  }

  @Get
  @Operation(
    summary = "List the menus",
    description = "Lists the menus of a restaurant.",
  )
  @ApiResponse(responseCode = "200", description = "Menus of the restaurant")
  suspend fun getRestaurantMenus(
    @PathVariable restaurantId: String,
  ): HttpResponse<GetRestaurantMenusResponse> {
    val command = GetRestaurantMenusCommand(restaurantId)
    return when (val result = menuService.getRestaurantMenus(command)) {
      is GetRestaurantMenusResult.Success -> HttpResponse.ok(result.toResponse())
    }
  }

  @Put("/{menuId}")
  @Operation(
    summary = "Update a menu",
    description = "Updates a menu.",
  )
  @ApiResponse(responseCode = "200", description = "Menu updated")
  @ApiResponse(responseCode = "401", description = "The caller is not allowed to update the menu")
  @ApiResponse(responseCode = "404", description = "Menu not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateMenu(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
    @Body request: UpdateMenuRequest,
  ): HttpResponse<UpdateMenuResponse> {
    val command = request.toCommand(restaurantId, menuId)
    return when (val result = menuService.updateMenu(command)) {
      is UpdateMenuResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateMenuResult.MenuNotFound -> throw NotFoundException("Menu not found")
      is UpdateMenuResult.Unauthorized -> throw UnauthorizedException("Unauthorized to update menu")
      is UpdateMenuResult.InvalidMenu -> throw ValidationException(result.error)
    }
  }

  @Delete("/{menuId}")
  @Operation(
    summary = "Delete a menu",
    description = "Deletes a menu.",
  )
  @ApiResponse(responseCode = "200", description = "Menu deleted")
  @ApiResponse(responseCode = "401", description = "The caller is not allowed to delete the menu")
  @ApiResponse(responseCode = "404", description = "Menu not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun deleteMenu(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
    @Body request: DeleteMenuRequest,
  ): HttpResponse<DeleteMenuResponse> {
    val command = request.toCommand(restaurantId, menuId)
    return when (val result = menuService.deleteMenu(command)) {
      is DeleteMenuResult.Success -> HttpResponse.ok(result.toResponse())
      is DeleteMenuResult.MenuNotFound -> throw NotFoundException("Menu not found")
      is DeleteMenuResult.Unauthorized -> throw UnauthorizedException("Unauthorized to delete menu")
      is DeleteMenuResult.InvalidMenu -> throw ValidationException(result.error)
    }
  }
}
