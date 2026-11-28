export class Cover {
  coverageCode: string = '';
  coverageName: string = '';
  risks: string[] = [];
  startDate: string = '';
  endDate: string = '';
  sumInsured: number = 0;
  premium: number = 0;
  deductibleId: number | null = null;
  deductibleText: string = '';

  constructor(data?: Partial<Cover>) {
    if (data) {
      Object.assign(this, data);
    }
  }
}
