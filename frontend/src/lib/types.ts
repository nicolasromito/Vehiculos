export type ImageUrls = {
  large: string;
  medium: string;
  thumb: string;
};

export type VehicleImage = {
  width: number;
  height: number;
  urls: ImageUrls;
};

export type VehicleSummary = {
  id: number;
  name: string;
  year: number;
  mileage: number;
  fuelType: string;
  transmission: string;
  price: number;
  currency: "ARS" | "USD";
  publicationUrl: string;
  cover?: VehicleImage | null;
};

export type VehicleDetail = Omit<VehicleSummary, "cover"> & {
  images: VehicleImage[];
};

export type Page<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};