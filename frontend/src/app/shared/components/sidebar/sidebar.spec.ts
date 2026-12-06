import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Sedbar } from './sidebar';

describe('Sedbar', () => {
  let component: Sedbar;
  let fixture: ComponentFixture<Sedbar>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Sedbar],
      providers: [provideRouter([])],
    }).compileComponents();

    fixture = TestBed.createComponent(Sedbar);
    component = fixture.componentInstance;
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });

  it('toggles the collapsed state', () => {
    expect(component.collapsed()).toBe(false);

    component.toggleSidebar();

    expect(component.collapsed()).toBe(true);
  });
});
