import { Cover } from './cover.model';
import { Person } from './person.model';
import { Contacts } from './contacts.model';
import { Identifier } from './identifier.model';
import { Address } from './address.model';
import { Device } from './device.model';
import { TravelSegment } from './travel-segment.model'

export class InsuredObject {
  ioType: string = '';
  sumInsured?: string;
  packageCode?: string;
  /** UI/box alias; wire JSON uses coverages */
  coverage?: Cover[];
  coverages?: Cover[];
  objectId?: string;
  person?: Person;
  contacts?: Contacts;
  identifiers?: Identifier;
  address?: Address; 
  device?: Device;
  travelSegment?: TravelSegment;
  //property?: Property 

  constructor(data?: Partial<InsuredObject>) {
    if (data) {
      Object.assign(this, data);

      if (data.device) {
        this.device = new Device(data.device);
      }

      const rawCoverages = (data as any).coverages ?? (data as any).coverage;
      if (Array.isArray(rawCoverages)) {
        this.coverages = rawCoverages.map((cover: any) => new Cover(cover));
        this.coverage = this.coverages;
      }

      if (data.person) {
        this.person = new Person(data.person);
      }

      if (data.contacts) {
        this.contacts = new Contacts(data.contacts);
      }

      if (data.identifiers) {
        this.identifiers = new Identifier(data.identifiers);
      }

      if (data.address) {
        this.address = new Address(data.address);
      }

      if (data.travelSegment) {
        this.travelSegment = new TravelSegment(data.travelSegment); 
      }
    }
  }
}
