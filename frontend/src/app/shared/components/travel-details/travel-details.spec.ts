import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { TravelDetails } from './travel-details';

describe('TravelDetails', () => {
  let component: TravelDetails;
  let fixture: ComponentFixture<TravelDetails>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [TravelDetails],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();

    fixture = TestBed.createComponent(TravelDetails);
    fixture.componentRef.setInput('travelId', 'test-travel-id');
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
