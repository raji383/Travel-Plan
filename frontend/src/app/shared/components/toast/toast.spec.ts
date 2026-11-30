import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ErrorMessage } from '../../../core/services/error-message';
import { Toast } from './toast';

describe('Toast', () => {
  let component: Toast;
  let fixture: ComponentFixture<Toast>;
  let errorMessage: ErrorMessage;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Toast],
    }).compileComponents();

    fixture = TestBed.createComponent(Toast);
    component = fixture.componentInstance;
    errorMessage = TestBed.inject(ErrorMessage);
    await fixture.whenStable();
  });

  afterEach(() => errorMessage.dismiss());

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('displays the current error and dismisses it when clicked', () => {
    errorMessage.show('The backend rejected the request');
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('The backend rejected the request');

    fixture.nativeElement.querySelector('button').click();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
  });

  it('does not render a snackbar when there is no current error', () => {
    expect(fixture.nativeElement.querySelector('[role="alert"]')).toBeNull();
  });
});
