/**
 * El backend guarda y devuelve los celulares como +549 + 10 digitos, pero los formularios
 * trabajan (y el backend recibe) solo los 10 digitos locales.
 */
export function toLocalPhone(phone: string | null | undefined): string {
  if (!phone) {
    return '';
  }
  const digits = phone.replace(/\D/g, '');
  return phone.trim().startsWith('+549') ? digits.slice(3) : digits;
}
