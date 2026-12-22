
import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import { getAuthApiUrl } from '../../config/api.config';

import {
  EmployeeCreateModel,
  EmployeeModel
} from '../../screens/internal/Employees/employee-modal/employee-modal';

import { EmployeeUpdateModel } from '../../screens/internal/models/employee-modal';

export interface EmployeeCreatedResponse {
  id: number;
  name: string;
  email: string;
  phone: string;
  role: string;
  pin?: string;
}

@Injectable({
  providedIn: 'root'
})
export class EmployeeService {

  private readonly apiUrl = getAuthApiUrl();

  constructor(
    private http: HttpClient
  ) {}

  getActiveStaff(): Observable<EmployeeModel[]> {
    return this.http.get<EmployeeModel[]>(
      `${this.apiUrl}/view-current-staff`,
      {
        withCredentials: true
      }
    );
  }

  getAllStaff(): Observable<EmployeeModel[]> {
    return this.http.get<EmployeeModel[]>(
      `${this.apiUrl}/view-history-staff`,
      {
        withCredentials: true
      }
    );
  }

  createEmployee(
    employee: EmployeeCreateModel
  ): Observable<EmployeeCreatedResponse> {
    return this.http.post<EmployeeCreatedResponse>(
      `${this.apiUrl}/register-employee`,
      employee,
      {
        withCredentials: true
      }
    );
  }

  updateEmployee(
    employee: EmployeeUpdateModel
  ): Observable<EmployeeModel> {
    return this.http.post<EmployeeModel>(
      `${this.apiUrl}/edit-employee`,
      employee,
      {
        withCredentials: true
      }
    );
  }

  resetPin(
    id: number,
    pin: string
  ): Observable<EmployeeCreatedResponse> {
    return this.http.put<EmployeeCreatedResponse>(
      `${this.apiUrl}/update-pin`,
      {
        id,
        pin
      },
      {
        withCredentials: true
      }
    );
  }

  dismissEmployee(id: number): Observable<any> {
    return this.http.put(
      `${this.apiUrl}/dismiss-employee`,
      {
        id
      },
      {
        withCredentials: true
      }
    );
  }

  rehireEmployee(id: number): Observable<any> {
    return this.http.put(
      `${this.apiUrl}/rehire-employee`,
      {
        id
      },
      {
        withCredentials: true
      }
    );
  }

  getEmployeeDetail(id: number): Observable<EmployeeModel> {
    return this.http.post<EmployeeModel>(
      `${this.apiUrl}/get-employee`,
      { id },
      {
        withCredentials: true
      }
    );
  }
}
