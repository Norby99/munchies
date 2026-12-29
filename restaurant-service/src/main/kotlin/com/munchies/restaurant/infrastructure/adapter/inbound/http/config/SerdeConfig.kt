package com.munchies.restaurant.infrastructure.adapter.inbound.http.config

import com.munchies.commons.infrastructure.adapter.ErrorResponse
import com.munchies.restaurant.infrastructure.adapter.dto.CapacityPolicyDto
import com.munchies.restaurant.infrastructure.adapter.dto.CategoryDto
import com.munchies.restaurant.infrastructure.adapter.dto.CookStationDto
import com.munchies.restaurant.infrastructure.adapter.dto.DeliveryZoneDto
import com.munchies.restaurant.infrastructure.adapter.dto.GeoPointDto
import com.munchies.restaurant.infrastructure.adapter.dto.KitchenSetupDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuItemDto
import com.munchies.restaurant.infrastructure.adapter.dto.MenuSummaryDto
import com.munchies.restaurant.infrastructure.adapter.dto.RestaurantDto
import com.munchies.restaurant.infrastructure.adapter.dto.TableDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityDto
import com.munchies.restaurant.infrastructure.adapter.dto.ValidityType
import com.munchies.restaurant.infrastructure.adapter.dto.VariationDto
import com.munchies.restaurant.infrastructure.adapter.dto.VariationOptionDto
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.CreateMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.CreateMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.DeleteMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.DeleteMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.GetRestaurantMenusResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.UpdateMenuRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.UpdateMenuResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.category.CreateCategoryRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.category.CreateCategoryResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.category.DeleteCategoryResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.category.UpdateCategoryRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.category.UpdateCategoryResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.CreateMenuItemRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.CreateMenuItemResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.DeleteMenuItemResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.UpdateMenuItemRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.menu.menuitem.UpdateMenuItemResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.CreateRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.CreateRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.DeleteRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.DeleteRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetCapacityPolicyResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetCuisinesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetDeliveryZonesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetKitchenSetupResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetManagerRestaurantsRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetManagerRestaurantsResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantLocationResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.GetTablesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.SearchRestaurantsResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCapacityPolicyRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCapacityPolicyResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateCuisinesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateDeliveryZonesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateDeliveryZonesResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateKitchenSetupRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateKitchenSetupResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantLocationRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantLocationResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateRestaurantResponse
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateTablesRequest
import com.munchies.restaurant.infrastructure.adapter.inbound.http.restaurant.UpdateTablesResponse
import io.micronaut.serde.annotation.SerdeImport
import jakarta.inject.Singleton

@SerdeImport(ErrorResponse::class)
@SerdeImport(TableDto::class)
@SerdeImport(GetTablesResponse::class)
@SerdeImport(UpdateTablesRequest::class)
@SerdeImport(UpdateTablesResponse::class)
@SerdeImport(DeliveryZoneDto::class)
@SerdeImport(GetDeliveryZonesResponse::class)
@SerdeImport(GetCuisinesResponse::class)
@SerdeImport(UpdateDeliveryZonesRequest::class)
@SerdeImport(UpdateCuisinesRequest::class)
@SerdeImport(UpdateDeliveryZonesResponse::class)
@SerdeImport(UpdateCuisinesResponse::class)
@SerdeImport(CookStationDto::class)
@SerdeImport(KitchenSetupDto::class)
@SerdeImport(GetKitchenSetupResponse::class)
@SerdeImport(UpdateKitchenSetupRequest::class)
@SerdeImport(UpdateKitchenSetupResponse::class)
@SerdeImport(CreateMenuRequest::class)
@SerdeImport(CreateMenuResponse::class)
@SerdeImport(ValidityType::class)
@SerdeImport(ValidityDto::class)
@SerdeImport(RestaurantDto::class)
@SerdeImport(VariationOptionDto::class)
@SerdeImport(VariationDto::class)
@SerdeImport(MenuSummaryDto::class)
@SerdeImport(MenuItemDto::class)
@SerdeImport(CategoryDto::class)
@SerdeImport(MenuDto::class)
@SerdeImport(UpdateMenuRequest::class)
@SerdeImport(UpdateMenuResponse::class)
@SerdeImport(GetMenuResponse::class)
@SerdeImport(GetRestaurantMenusResponse::class)
@SerdeImport(DeleteMenuRequest::class)
@SerdeImport(DeleteMenuResponse::class)
@SerdeImport(CreateCategoryRequest::class)
@SerdeImport(CreateCategoryResponse::class)
@SerdeImport(UpdateCategoryRequest::class)
@SerdeImport(UpdateCategoryResponse::class)
@SerdeImport(DeleteCategoryResponse::class)
@SerdeImport(CreateMenuItemRequest::class)
@SerdeImport(CreateMenuItemResponse::class)
@SerdeImport(UpdateMenuItemRequest::class)
@SerdeImport(UpdateMenuItemResponse::class)
@SerdeImport(DeleteMenuItemResponse::class)
@SerdeImport(CreateRestaurantRequest::class)
@SerdeImport(CreateRestaurantResponse::class)
@SerdeImport(UpdateRestaurantRequest::class)
@SerdeImport(UpdateRestaurantResponse::class)
@SerdeImport(DeleteRestaurantRequest::class)
@SerdeImport(DeleteRestaurantResponse::class)
@SerdeImport(GetRestaurantResponse::class)
@SerdeImport(GetManagerRestaurantsRequest::class)
@SerdeImport(GetManagerRestaurantsResponse::class)
@SerdeImport(SearchRestaurantsResponse::class)
@SerdeImport(CapacityPolicyDto::class)
@SerdeImport(GeoPointDto::class)
@SerdeImport(GetCapacityPolicyResponse::class)
@SerdeImport(UpdateCapacityPolicyRequest::class)
@SerdeImport(UpdateCapacityPolicyResponse::class)
@SerdeImport(GetRestaurantLocationResponse::class)
@SerdeImport(UpdateRestaurantLocationRequest::class)
@SerdeImport(UpdateRestaurantLocationResponse::class)
@Singleton
class SerdeConfig
