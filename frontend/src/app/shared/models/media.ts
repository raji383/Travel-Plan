export interface MediaResponse {
  id: string;
  url: string;
  publicId: string;
}


export interface CreateMedia {

  travelId: string;
  media: File[];
}
