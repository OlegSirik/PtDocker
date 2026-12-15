export class BoxCover {
  coverageCode: string = '';
  coverageName: string = '';
  risks: string[] = [];
  startDate: string = '';
  endDate: string = '';
  sumInsured: string = '';
  premium: string = '';
  deductibleType: string = '';
  deductible: string = '';
  sumInsuredCur: string = '';
  premiumCur: string = '';
  deductibleCur: string = '';
  deductiblePercent: string = '';
  deductibleMin: string = '';
  deductibleUnit: string = '';
  deductibleSpecific: string = '';
  deductibleId: string = '';
  deductibleText: string = '';

  constructor(data?: Partial<BoxCover>) {
    if (data) {
      Object.assign(this, data);
    }
  }
}
