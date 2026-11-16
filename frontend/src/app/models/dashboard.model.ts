import { Appointment } from './appointment.model';

export interface DailyCount {
  date: string;
  count: number;
}

/** Mirrors DashboardStatisticsResponse.java */
export interface DashboardStatistics {
  totalPatients: number;
  totalDoctors: number;
  totalAppointments: number;
  todaysAppointments: number;
  scheduledAppointments: number;
  completedAppointments: number;
  cancelledAppointments: number;
  appointmentsLast7Days: DailyCount[];
  recentAppointments: Appointment[];
}
