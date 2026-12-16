import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { PzAccessQr } from './pz-access-qr';

const qrcode = vi.hoisted(() => ({ toDataURL: vi.fn() }));

vi.mock('qrcode', () => ({
  default: { toDataURL: qrcode.toDataURL },
}));

async function settle(): Promise<void> {
  await Promise.resolve();
  await Promise.resolve();
}

describe('PzAccessQr', () => {
  let http: HttpTestingController;
  let fixture: ComponentFixture<PzAccessQr> | null = null;

  beforeEach(async () => {
    qrcode.toDataURL.mockResolvedValue('data:image/png;base64,QR');
    await TestBed.configureTestingModule({
      imports: [PzAccessQr],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    fixture?.destroy();
    fixture = null;
    http.verify();
  });

  it('genera y muestra el QR al iniciar', async () => {
    fixture = TestBed.createComponent(PzAccessQr);
    fixture.detectChanges();

    http.expectOne('/api/v1/me/access-qr').flush({
      token: 'token-abc',
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      credentialId: 7,
    });
    await settle();
    fixture.detectChanges();

    const image = fixture.nativeElement.querySelector(
      'img.pz-qr-image',
    ) as HTMLImageElement | null;
    expect(image).not.toBeNull();
    expect(image?.getAttribute('src')).toContain('data:image/png');
    expect(fixture.nativeElement.textContent).toContain('Activo');
    expect(qrcode.toDataURL).toHaveBeenCalledWith('token-abc', expect.any(Object));
  });

  it('muestra el error de la API y oculta el QR', async () => {
    fixture = TestBed.createComponent(PzAccessQr);
    fixture.detectChanges();

    http.expectOne('/api/v1/me/access-qr').flush(
      { code: 'CREDENTIAL_REVOKED', detail: 'Credencial revocada.' },
      { status: 409, statusText: 'Conflict' },
    );
    await settle();
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Credencial revocada.');
    expect(fixture.nativeElement.querySelector('img.pz-qr-image')).toBeNull();
  });

  it('vuelve a pedir el QR al pulsar actualizar', async () => {
    fixture = TestBed.createComponent(PzAccessQr);
    fixture.detectChanges();

    http.expectOne('/api/v1/me/access-qr').flush({
      token: 'token-1',
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      credentialId: 7,
    });
    await settle();
    fixture.detectChanges();

    const button = fixture.nativeElement.querySelector(
      'header button',
    ) as HTMLButtonElement;
    button.click();

    const request = http.expectOne('/api/v1/me/access-qr');
    request.flush({
      token: 'token-2',
      expiresAt: new Date(Date.now() + 60_000).toISOString(),
      credentialId: 7,
    });
    await settle();
    fixture.detectChanges();

    expect(qrcode.toDataURL).toHaveBeenLastCalledWith('token-2', expect.any(Object));
  });
});
