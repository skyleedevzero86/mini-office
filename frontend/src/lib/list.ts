export const LIST_SIZE = 10

export const matchesKeyword = (keyword: string, ...values: Array<string | number | null | undefined>) => {
  const needle = keyword.trim().toLowerCase()
  if (!needle) return true
  return values.some((value) => value !== null && value !== undefined && String(value).toLowerCase().includes(needle))
}
