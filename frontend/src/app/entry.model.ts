export interface Entry {
  entryId?: string;
  machineId: string;
  shiftDate: string;   // yyyy-MM-dd
  hour: number;        // 0..23
  producedQty: number;
  rejectedQty: number;
}

export const MACHINES = ['IMM-01', 'IMM-02', 'IMM-03'];
