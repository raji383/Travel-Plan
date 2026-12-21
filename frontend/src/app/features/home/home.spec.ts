import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { TravelService } from '../../core/services/travel-service';
import { Home } from './home';

describe('Home', () => {
  let component: Home;
  let fixture: ComponentFixture<Home>;
  const travelService = {
    search: vi.fn().mockReturnValue(of({ content: [], totalElements: 0, totalPages: 0 })),
    suggestions: vi.fn().mockReturnValue(of([])),
  };
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Home],
      providers: [provideRouter([]), { provide: TravelService, useValue: travelService }],
    }).compileComponents();

    fixture = TestBed.createComponent(Home);
    component = fixture.componentInstance;
    fixture.detectChanges();
    await fixture.whenStable();
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('shows the travel browser without a travel manager request card', () => {
    expect(fixture.nativeElement.querySelector('app-travels')).toBeTruthy();
    expect(fixture.nativeElement.textContent).not.toContain('Become a travel manager');
  });
});
