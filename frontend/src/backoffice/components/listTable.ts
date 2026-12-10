export const LIST_PAGE_SIZE = 10

export const LIST_SCROLL = { x: 'max-content' as const, y: 'calc(100vh - 430px)' }

export const listPagination = (current: number, total: number, onChange: (page: number) => void) => ({
  current,
  pageSize: LIST_PAGE_SIZE,
  total,
  onChange,
  showSizeChanger: false,
  showTotal: (all: number) => `전체 ${all}건`,
})

export const localPagination = {
  pageSize: LIST_PAGE_SIZE,
  showSizeChanger: false,
  showTotal: (all: number) => `전체 ${all}건`,
}

export const includesKeyword = (keyword: string, ...values: Array<string | number | null | undefined>) => {
  const needle = keyword.trim().toLowerCase()
  if (!needle) return true
  return values.some((value) => value !== null && value !== undefined && String(value).toLowerCase().includes(needle))
}
