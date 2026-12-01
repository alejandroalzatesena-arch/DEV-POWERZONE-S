import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { AssignmentService } from './assignment.service';

describe('AssignmentService', () => {
  let service: AssignmentService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(AssignmentService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('asigna una rutina a un miembro', () => {
    service.create({ routineId: 10, userId: 5 }).subscribe();

    const request = http.expectOne('/api/v1/assignments');
    expect(request.request.method).toBe('POST');
    expect(request.request.body).toEqual({ routineId: 10, userId: 5 });
    request.flush({});
  });

  it('lista las asignaciones del gimnasio', () => {
    service.list().subscribe();
    const request = http.expectOne('/api/v1/assignments');
    expect(request.request.method).toBe('GET');
    request.flush([]);
  });
});
