/**
 * TypeScript interfaces describe the SHAPE of JSON coming from the Spring Boot API.
 * They mirror the Java DTO records (for example PageResponse<T>) – like a Java interface,
 * they exist only at compile time and produce no JavaScript.
 */
export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  first: boolean;
  last: boolean;
}

/** Common paging/sorting parameters for list endpoints. */
export interface PageQuery {
  page?: number;
  size?: number;
  sort?: string; // e.g. "lastName,asc"
}
