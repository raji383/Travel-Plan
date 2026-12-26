export interface Feedback {
  id: string;
  travelId: string;
  subscriptionId: string;
  travelerId: string;
  rating: number;
  comment: string;
  createdAt: string; // Instant: ISO 8601
  updatedAt: string; // Instant: ISO 8601
}

export interface CreateFeedbackRequest {
  subscriptionId: string;
  rating: number;
  comment: string;
}

export type FeedbackRating = 1 | 2 | 3 | 4 | 5;
