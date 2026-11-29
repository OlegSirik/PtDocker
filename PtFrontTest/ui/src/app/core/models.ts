export interface SessionView {
  authenticated: boolean;
  tenantCode?: string;
  userLogin?: string;
  clientId?: string;
}

export interface InsuranceCompany {
  id?: number;
  code?: string;
  name?: string;
  status?: string;
}

export interface BusinessLine {
  id?: number;
  mpCode: string;
  mpName?: string;
}

export interface PolicyForm {
  pageId: string;
  title?: string;
  ioType?: string;
}

export interface ProductListItem {
  id?: number;
  lob: string;
  code: string;
  name: string;
  prodVersionNo?: number | null;
  devVersionNo?: number | null;
}

export interface Product {
  id?: number;
  lob: string;
  code: string;
  name: string;
  insCompanyId?: number | null;
  versionNo: number;
  versionStatus?: string;
  phType?: string;
  ioType?: string;
  policyFormPageId?: string | null;
  waitingPeriod?: { validatorType?: string | null; validatorValue?: string };
  policyTerm?: { validatorType?: string | null; validatorValue?: string };
  numberGenerator?: {
    mask?: string;
    maxValue?: number;
    resetPolicy?: string;
    xorMask?: string;
  };
  rules?: { insuredEqualsPolicyHolder?: boolean };
  [key: string]: unknown;
}
