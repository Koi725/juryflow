/** Is the server there and is its database answering? Never throws: a failure is "down". */
export interface HealthService {
  isUp(): Promise<boolean>;
}
