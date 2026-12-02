import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable } from '@angular/core';
import { Observable } from 'rxjs';
import { environment } from '../environments/environment';
import { Entry } from './entry.model';

@Injectable({ providedIn: 'root' })
export class EntryService {
  private readonly url = environment.apiUrl + '/entries';

  constructor(private http: HttpClient) {}

  list(machineId: string, date: string): Observable<Entry[]> {
    const params = new HttpParams().set('machineId', machineId).set('date', date);
    return this.http.get<Entry[]>(this.url, { params });
  }

  create(entry: Entry): Observable<Entry> {
    return this.http.post<Entry>(this.url, entry);
  }

  /** The backend only changes the two quantities. */
  update(entryId: string, producedQty: number, rejectedQty: number): Observable<Entry> {
    return this.http.put<Entry>(`${this.url}/${entryId}`, { producedQty, rejectedQty });
  }

  delete(entryId: string): Observable<void> {
    return this.http.delete<void>(`${this.url}/${entryId}`);
  }
}
