export type ReportTargetType = 'MANAGER' | 'TRAVEL';

export type ReportStatus =
  | 'PENDING'
  | 'REVIEWED'
  | 'RESOLVED'
  | 'REJECTED';

export interface Report {
  id: string;
  reporterId: string;
  targetType: ReportTargetType;
  targetId: string;
  description: string;
  status: ReportStatus;
  adminNote: string | null;
  reviewedBy: string | null;
  createdAt: string;
  updatedAt: string;
}

export interface CreateReportRequest {
  targetType: ReportTargetType;
  targetId: string;
  description: string;
}

export interface UpdateReportStatusRequest {
  status: ReportStatus;
  adminNote?: string | null;
}

export interface ManagerReportCountResponse {
  reportCount: number;
}