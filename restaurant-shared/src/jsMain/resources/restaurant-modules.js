// restaurant-modules.js
const generated = require("./munchies-restaurant-shared.js");
const _restaurant = generated.com.munchies.restaurant;
const _adapter = _restaurant.infrastructure.adapter;
const _inbound = _adapter.inbound;
const _httpRestaurant = _inbound.http.restaurant;
const _httpMenu = _inbound.http.menu;
const _httpMenuCategory = _httpMenu.category;
const _httpMenuMenuItem = _httpMenu.menuitem;
const _dto = _adapter.dto;

module.exports = {
  RestaurantDto: _dto.RestaurantDto,
  TableDto: _dto.TableDto,
  DeliveryZoneDto: _dto.DeliveryZoneDto,
  CookStationDto: _dto.CookStationDto,
  KitchenSetupDto: _dto.KitchenSetupDto,

  RestaurantServiceConfig: _inbound.web.config.RestaurantServiceConfig,
  MenuServiceConfig: _inbound.web.config.MenuServiceConfig,

  // ---- Restaurant API ----
  CreateRestaurantAPI: _inbound.JsCreateRestaurantAPI,
  CreateRestaurantRequest: _httpRestaurant.CreateRestaurantRequest,
  createRestaurantRequestFromJson: _httpRestaurant.createRestaurantRequestFromJson,
  CreateRestaurantResponse: _httpRestaurant.CreateRestaurantResponse,
  createRestaurantResponseFromJson: _httpRestaurant.createRestaurantResponseFromJson,

  GetRestaurantAPI: _inbound.JsGetRestaurantAPI,
  GetRestaurantRequest: _httpRestaurant.GetRestaurantRequest,
  GetRestaurantResponse: _httpRestaurant.GetRestaurantResponse,
  getRestaurantResponseFromJson: _httpRestaurant.getRestaurantResponseFromJson,

  SearchRestaurantsAPI: _inbound.JsSearchRestaurantsAPI,
  SearchRestaurantsResponse: _httpRestaurant.SearchRestaurantsResponse,
  searchRestaurantsResponseFromJson: _httpRestaurant.searchRestaurantsResponseFromJson,

  GetManagerRestaurantsAPI: _inbound.JsGetManagerRestaurantsAPI,
  GetManagerRestaurantsRequest: _httpRestaurant.GetManagerRestaurantsRequest,
  GetManagerRestaurantsResponse: _httpRestaurant.GetManagerRestaurantsResponse,
  getManagerRestaurantsResponseFromJson: _httpRestaurant.getManagerRestaurantsResponseFromJson,

  UpdateRestaurantAPI: _inbound.JsUpdateRestaurantAPI,
  UpdateRestaurantRequest: _httpRestaurant.UpdateRestaurantRequest,
  updateRestaurantRequestFromJson: _httpRestaurant.updateRestaurantRequestFromJson,
  UpdateRestaurantResponse: _httpRestaurant.UpdateRestaurantResponse,
  updateRestaurantResponseFromJson: _httpRestaurant.updateRestaurantResponseFromJson,

  DeleteRestaurantAPI: _inbound.JsDeleteRestaurantAPI,
  DeleteRestaurantRequest: _httpRestaurant.DeleteRestaurantRequest,
  deleteRestaurantRequestFromJson: _httpRestaurant.deleteRestaurantRequestFromJson,
  DeleteRestaurantResponse: _httpRestaurant.DeleteRestaurantResponse,
  deleteRestaurantResponseFromJson: _httpRestaurant.deleteRestaurantResponseFromJson,

  GetCapacityPolicyAPI: _inbound.JsGetCapacityPolicyAPI,
  GetCapacityPolicyResponse: _httpRestaurant.GetCapacityPolicyResponse,
  getCapacityPolicyResponseFromJson: _httpRestaurant.getCapacityPolicyResponseFromJson,

  UpdateCapacityPolicyAPI: _inbound.JsUpdateCapacityPolicyAPI,
  UpdateCapacityPolicyRequest: _httpRestaurant.UpdateCapacityPolicyRequest,
  updateCapacityPolicyRequestFromJson: _httpRestaurant.updateCapacityPolicyRequestFromJson,
  UpdateCapacityPolicyResponse: _httpRestaurant.UpdateCapacityPolicyResponse,
  updateCapacityPolicyResponseFromJson: _httpRestaurant.updateCapacityPolicyResponseFromJson,

  GetRestaurantLocationAPI: _inbound.JsGetRestaurantLocationAPI,
  GetRestaurantLocationResponse: _httpRestaurant.GetRestaurantLocationResponse,
  getRestaurantLocationResponseFromJson: _httpRestaurant.getRestaurantLocationResponseFromJson,

  UpdateRestaurantLocationAPI: _inbound.JsUpdateRestaurantLocationAPI,
  UpdateRestaurantLocationRequest: _httpRestaurant.UpdateRestaurantLocationRequest,
  updateRestaurantLocationRequestFromJson: _httpRestaurant.updateRestaurantLocationRequestFromJson,
  UpdateRestaurantLocationResponse: _httpRestaurant.UpdateRestaurantLocationResponse,
  updateRestaurantLocationResponseFromJson: _httpRestaurant.updateRestaurantLocationResponseFromJson,

  GetTablesAPI: _inbound.JsGetTablesAPI,
  GetTablesResponse: _httpRestaurant.GetTablesResponse,
  getTablesResponseFromJson: _httpRestaurant.getTablesResponseFromJson,

  UpdateTablesAPI: _inbound.JsUpdateTablesAPI,
  UpdateTablesRequest: _httpRestaurant.UpdateTablesRequest,
  updateTablesRequestFromJson: _httpRestaurant.updateTablesRequestFromJson,
  UpdateTablesResponse: _httpRestaurant.UpdateTablesResponse,
  updateTablesResponseFromJson: _httpRestaurant.updateTablesResponseFromJson,

  GetDeliveryZonesAPI: _inbound.JsGetDeliveryZonesAPI,
  GetDeliveryZonesResponse: _httpRestaurant.GetDeliveryZonesResponse,
  getDeliveryZonesResponseFromJson: _httpRestaurant.getDeliveryZonesResponseFromJson,

  UpdateDeliveryZonesAPI: _inbound.JsUpdateDeliveryZonesAPI,
  UpdateDeliveryZonesRequest: _httpRestaurant.UpdateDeliveryZonesRequest,
  updateDeliveryZonesRequestFromJson: _httpRestaurant.updateDeliveryZonesRequestFromJson,
  UpdateDeliveryZonesResponse: _httpRestaurant.UpdateDeliveryZonesResponse,
  updateDeliveryZonesResponseFromJson: _httpRestaurant.updateDeliveryZonesResponseFromJson,

  GetCuisinesAPI: _inbound.JsGetCuisinesAPI,
  GetCuisinesResponse: _httpRestaurant.GetCuisinesResponse,
  getCuisinesResponseFromJson: _httpRestaurant.getCuisinesResponseFromJson,

  UpdateCuisinesAPI: _inbound.JsUpdateCuisinesAPI,
  UpdateCuisinesRequest: _httpRestaurant.UpdateCuisinesRequest,
  updateCuisinesRequestFromJson: _httpRestaurant.updateCuisinesRequestFromJson,
  UpdateCuisinesResponse: _httpRestaurant.UpdateCuisinesResponse,
  updateCuisinesResponseFromJson: _httpRestaurant.updateCuisinesResponseFromJson,

  GetKitchenSetupAPI: _inbound.JsGetKitchenSetupAPI,
  GetKitchenSetupResponse: _httpRestaurant.GetKitchenSetupResponse,
  getKitchenSetupResponseFromJson: _httpRestaurant.getKitchenSetupResponseFromJson,

  UpdateKitchenSetupAPI: _inbound.JsUpdateKitchenSetupAPI,
  UpdateKitchenSetupRequest: _httpRestaurant.UpdateKitchenSetupRequest,
  updateKitchenSetupRequestFromJson: _httpRestaurant.updateKitchenSetupRequestFromJson,
  UpdateKitchenSetupResponse: _httpRestaurant.UpdateKitchenSetupResponse,
  updateKitchenSetupResponseFromJson: _httpRestaurant.updateKitchenSetupResponseFromJson,

  // ---- Menu API ----
  CreateMenuAPI: _inbound.JsCreateMenuAPI,
  GetMenuAPI: _inbound.JsGetMenuAPI,
  GetRestaurantMenusAPI: _inbound.JsGetRestaurantMenusAPI,
  UpdateMenuAPI: _inbound.JsUpdateMenuAPI,
  DeleteMenuAPI: _inbound.JsDeleteMenuAPI,

  // ---- Menu ----
  CreateMenuRequest: _httpMenu.CreateMenuRequest,
  createMenuRequestFromJson: _httpMenu.createMenuRequestFromJson,
  CreateMenuResponse: _httpMenu.CreateMenuResponse,
  createMenuResponseFromJson: _httpMenu.createMenuResponseFromJson,

  GetMenuRequest: _httpMenu.GetMenuRequest,
  getMenuRequestFromJson: _httpMenu.getMenuRequestFromJson,
  GetMenuResponse: _httpMenu.GetMenuResponse,
  getMenuResponseFromJson: _httpMenu.getMenuResponseFromJson,

  GetRestaurantMenusRequest: _httpMenu.GetRestaurantMenusRequest,
  GetRestaurantMenusResponse: _httpMenu.GetRestaurantMenusResponse,
  getRestaurantMenusResponseFromJson: _httpMenu.getRestaurantMenusResponseFromJson,

  UpdateMenuRequest: _httpMenu.UpdateMenuRequest,
  updateMenuRequestFromJson: _httpMenu.updateMenuRequestFromJson,
  UpdateMenuResponse: _httpMenu.UpdateMenuResponse,
  updateMenuResponseFromJson: _httpMenu.updateMenuResponseFromJson,

  DeleteMenuRequest: _httpMenu.DeleteMenuRequest,
  deleteMenuRequestFromJson: _httpMenu.deleteMenuRequestFromJson,
  DeleteMenuResponse: _httpMenu.DeleteMenuResponse,
  deleteMenuResponseFromJson: _httpMenu.deleteMenuResponseFromJson,

  // ---- Category API ----
  CreateCategoryAPI: _inbound.JsCreateCategoryAPI,
  UpdateCategoryAPI: _inbound.JsUpdateCategoryAPI,
  DeleteCategoryAPI: _inbound.JsDeleteCategoryAPI,

  // ---- Category ----
  CreateCategoryRequest: _httpMenuCategory.CreateCategoryRequest,
  createCategoryRequestFromJson: _httpMenuCategory.createCategoryRequestFromJson,
  CreateCategoryResponse: _httpMenuCategory.CreateCategoryResponse,
  createCategoryResponseFromJson: _httpMenuCategory.createCategoryResponseFromJson,

  UpdateCategoryRequest: _httpMenuCategory.UpdateCategoryRequest,
  updateCategoryRequestFromJson: _httpMenuCategory.updateCategoryRequestFromJson,
  UpdateCategoryResponse: _httpMenuCategory.UpdateCategoryResponse,
  updateCategoryResponseFromJson: _httpMenuCategory.updateCategoryResponseFromJson,

  DeleteCategoryResponse: _httpMenuCategory.DeleteCategoryResponse,
  deleteCategoryResponseFromJson: _httpMenuCategory.deleteCategoryResponseFromJson,

  // ---- Menu Item API ----
  CreateMenuItemAPI: _inbound.JsCreateMenuItemAPI,
  UpdateMenuItemAPI: _inbound.JsUpdateMenuItemAPI,
  RemoveMenuItemAPI: _inbound.JsRemoveMenuItemAPI,

  // ---- Menu Item ----
  CreateMenuItemRequest: _httpMenuMenuItem.CreateMenuItemRequest,
  createMenuItemRequestFromJson: _httpMenuMenuItem.createMenuItemRequestFromJson,
  CreateMenuItemResponse: _httpMenuMenuItem.CreateMenuItemResponse,
  createMenuItemResponseFromJson: _httpMenuMenuItem.createMenuItemResponseFromJson,

  UpdateMenuItemRequest: _httpMenuMenuItem.UpdateMenuItemRequest,
  updateMenuItemRequestFromJson: _httpMenuMenuItem.updateMenuItemRequestFromJson,
  UpdateMenuItemResponse: _httpMenuMenuItem.UpdateMenuItemResponse,
  updateMenuItemResponseFromJson: _httpMenuMenuItem.updateMenuItemResponseFromJson,

  DeleteMenuItemResponse: _httpMenuMenuItem.DeleteMenuItemResponse,
  deleteMenuItemResponseFromJson: _httpMenuMenuItem.deleteMenuItemResponseFromJson,
};
