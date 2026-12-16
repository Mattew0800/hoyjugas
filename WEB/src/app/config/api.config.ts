export function getAuthApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/auth`;
}

export function getUserApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/user`;
}

export function getBookingApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/bookings`;
}

export function getSpaceApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/internal/spaces`;
}

export function getAdminSpaceApiUrl(): string {

  const host = window.location.hostname;

  return `http://${host}:8080/hoyjugas/admin/spaces`;

}

export function getAdminConfigApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/admin/config`;
}

export function getComplexScheduleApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/complex-schedule`;
}

export function getRecurringBookingApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/recurring-bookings`;
}

export function getProductApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/product`;
}

export function getCategoryApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/category`;
}

export function getSupplierApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/suppliers`;
}

export function getInventoryApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/inventory`;
}


export function getSaleApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/sales`;
}

export function getGoodsReceiptApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/goods-receipt`;
}

export function getExpenseApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/expenses`;
}

export function getCashMovementApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/cash-movements`;
}

export function getExcelApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/excel`;
}

export function getAccountBalanceApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/account-balance`;
}

export function getTicketApiUrl(): string {
  const host = window.location.hostname;
  return `http://${host}:8080/hoyjugas/tickets`;
}
