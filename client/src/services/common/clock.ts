export interface Clock {
  now(): Date;
}

export class FixedClock implements Clock {
  private current: Date;

  constructor(iso: string) {
    this.current = new Date(iso);
  }

  now(): Date {
    return new Date(this.current);
  }

  set(iso: string): void {
    this.current = new Date(iso);
  }
}

/** The real time, used when the data comes from the server. */
export class SystemClock implements Clock {
  now(): Date {
    return new Date();
  }
}
