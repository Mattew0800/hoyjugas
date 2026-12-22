
function getApiBaseUrl(): string {
  const { hostname, origin, protocol } = window.location;

  if (hostname === 'localhost' || hostname === '127.0.0.1') {
    return 'http://localhost:8080/hoyjugas';
  }

  if (protocol !== 'https:') {
    throw new Error('La aplicación debe ejecutarse mediante HTTPS.');
  }

  return `${origin}/hoyjugas`;
}

export function getAuthApiUrl(): string {
  return `${getApiBaseUrl()}/auth`;
}

export function getUserApiUrl(): string {
  return `${getApiBaseUrl()}/user`;
}

export function getBookingApiUrl(): string {
  return `${getApiBaseUrl()}/bookings`;
}

export function getSpaceApiUrl(): string {
  return `${getApiBaseUrl()}/internal/spaces`;
}

export function getAdminSpaceApiUrl(): string {
  return `${getApiBaseUrl()}/admin/spaces`;
}

export function getAdminConfigApiUrl(): string {
  return `${getApiBaseUrl()}/admin/config`;
}

export function getComplexScheduleApiUrl(): string {
  return `${getApiBaseUrl()}/complex-schedule`;
}

export function getRecurringBookingApiUrl(): string {
  return `${getApiBaseUrl()}/recurring-bookings`;
}

export function getProductApiUrl(): string {
  return `${getApiBaseUrl()}/product`;
}

export function getCategoryApiUrl(): string {
  return `${getApiBaseUrl()}/category`;
}

export function getSupplierApiUrl(): string {
  return `${getApiBaseUrl()}/suppliers`;
}

export function getInventoryApiUrl(): string {
  return `${getApiBaseUrl()}/inventory`;
}

export function getSaleApiUrl(): string {
  return `${getApiBaseUrl()}/sales`;
}

export function getGoodsReceiptApiUrl(): string {
  return `${getApiBaseUrl()}/goods-receipt`;
}

export function getExpenseApiUrl(): string {
  return `${getApiBaseUrl()}/expenses`;
}

export function getCashMovementApiUrl(): string {
  return `${getApiBaseUrl()}/cash-movements`;
}

export function getExcelApiUrl(): string {
  return `${getApiBaseUrl()}/excel`;
}

export function getAccountBalanceApiUrl(): string {
  return `${getApiBaseUrl()}/account-balance`;
}

export function getTicketApiUrl(): string {
  return `${getApiBaseUrl()}/tickets`;
}
