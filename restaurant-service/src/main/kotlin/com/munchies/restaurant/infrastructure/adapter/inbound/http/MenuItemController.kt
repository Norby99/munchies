package com.munchies.restaurant.infrastructure.adapter.inbound.http

import com.munchies.restaurant.application.MenuService
import com.munchies.restaurant.application.usecase.menu.CreateMenuItemResult
import com.munchies.restaurant.application.usecase.menu.DeleteMenuItemCommand
import com.munchies.restaurant.application.usecase.menu.RemoveMenuItemResult
import com.munchies.restaurant.application.usecase.menu.UpdateMenuItemResult
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.NotFoundException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.exception.ValidationException
import com.munchies.restaurant.infrastructure.adapter.inbound.http.mapper.*
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.CreateMenuItemRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.CreateMenuItemResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.DeleteMenuItemResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.UpdateMenuItemRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.UpdateMenuItemResponse
import io.micronaut.http.HttpResponse
import io.micronaut.http.annotation.Body
import io.micronaut.http.annotation.Controller
import io.micronaut.http.annotation.Delete
import io.micronaut.http.annotation.PathVariable
import io.micronaut.http.annotation.Post
import io.micronaut.http.annotation.Put
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.responses.ApiResponse

@Controller("/restaurant/{restaurantId}/menus/{menuId}/categories/{categoryId}/items")
class MenuItemController(private val menuService: MenuService) {

  @Post
  @Operation(
    summary = "Create a menu item",
    description = "Adds an item to a category.",
  )
  @ApiResponse(responseCode = "201", description = "Item created")
  @ApiResponse(responseCode = "404", description = "Menu not found or category not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun createMenuItem(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
    @PathVariable categoryId: String,
    @Body request: CreateMenuItemRequest,
  ): HttpResponse<CreateMenuItemResponse> {
    val command = request.toCommand(restaurantId, menuId, categoryId)
    return when (val result = menuService.createMenuItem(command)) {
      is CreateMenuItemResult.Success -> HttpResponse.created(result.toResponse())
      is CreateMenuItemResult.MenuNotFound -> throw NotFoundException("Menu not found")
      is CreateMenuItemResult.CategoryNotFound -> throw NotFoundException("Category not found")
      is CreateMenuItemResult.InvalidItem -> throw ValidationException(result.error)
    }
  }

  @Put("/{itemId}")
  @Operation(
    summary = "Update a menu item",
    description = "Updates an item of a category.",
  )
  @ApiResponse(responseCode = "200", description = "Item updated")
  @ApiResponse(responseCode = "404", description = "Menu not found or category not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun updateMenuItem(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
    @PathVariable categoryId: String,
    @PathVariable itemId: String,
    @Body request: UpdateMenuItemRequest,
  ): HttpResponse<UpdateMenuItemResponse> {
    val command = request.toCommand(restaurantId, menuId, categoryId, itemId)
    return when (val result = menuService.updateMenuItem(command)) {
      is UpdateMenuItemResult.Success -> HttpResponse.ok(result.toResponse())
      is UpdateMenuItemResult.MenuNotFound -> throw NotFoundException("Menu not found")
      is UpdateMenuItemResult.CategoryNotFound -> throw NotFoundException("Category not found")
      is UpdateMenuItemResult.InvalidItem -> throw ValidationException(result.error)
    }
  }

  @Delete("/{itemId}")
  @Operation(
    summary = "Remove a menu item",
    description = "Removes an item from a category.",
  )
  @ApiResponse(responseCode = "200", description = "Item removed")
  @ApiResponse(responseCode = "404", description = "Menu not found or category not found")
  @ApiResponse(responseCode = "422", description = "The request is not valid")
  suspend fun removeMenuItem(
    @PathVariable restaurantId: String,
    @PathVariable menuId: String,
    @PathVariable categoryId: String,
    @PathVariable itemId: String,
  ): HttpResponse<DeleteMenuItemResponse> {
    val command = DeleteMenuItemCommand(restaurantId, menuId, categoryId, itemId)
    return when (val result = menuService.deleteMenuItem(command)) {
      is RemoveMenuItemResult.Success -> HttpResponse.ok(DeleteMenuItemResponse(itemId))
      is RemoveMenuItemResult.MenuNotFound -> throw NotFoundException("Menu not found")
      is RemoveMenuItemResult.CategoryNotFound -> throw NotFoundException("Category not found")
      is RemoveMenuItemResult.InvalidItem -> throw ValidationException(result.error)
    }
  }
}
