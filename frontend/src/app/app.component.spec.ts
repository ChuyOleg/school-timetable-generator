import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { RouterTestingModule } from '@angular/router/testing';
import { AppComponent } from './app.component';

@Component({ selector: 'app-navigation', template: '' })
class NavigationStubComponent {}

@Component({ selector: 'app-global-error', template: '' })
class GlobalErrorStubComponent {}

@Component({ selector: 'app-footer', template: '' })
class FooterStubComponent {}

@Component({ selector: 'app-routed-page-stub', template: 'Routed page' })
class RoutedPageStubComponent {}

describe('AppComponent', () => {
  let fixture: ComponentFixture<AppComponent>;
  let router: Router;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [
        RouterTestingModule.withRoutes([
          { path: 'timetable', component: RoutedPageStubComponent },
          { path: 'login', component: RoutedPageStubComponent },
          { path: 'registration', component: RoutedPageStubComponent }
        ])
      ],
      declarations: [
        AppComponent,
        NavigationStubComponent,
        GlobalErrorStubComponent,
        FooterStubComponent,
        RoutedPageStubComponent
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AppComponent);
    router = TestBed.inject(Router);
    fixture.detectChanges();
  });

  it('renders navigation, the global error area, and a footer around the timetable page', async () => {
    await fixture.ngZone!.run(() => router.navigateByUrl('/timetable'));
    fixture.detectChanges();

    const element: HTMLElement = fixture.nativeElement;
    expect(element.querySelector('app-navigation')).not.toBeNull();
    expect(element.querySelector('app-footer')).not.toBeNull();
    expect(element.querySelectorAll('app-global-error').length).toBe(1);
    expect(element.querySelector('app-routed-page-stub')?.textContent).toBe('Routed page');
  });

  for (const path of ['/login', '/registration']) {
    it('renders ' + path + ' and the global error area without navigation or footer', async () => {
      await fixture.ngZone!.run(() => router.navigateByUrl(path));
      fixture.detectChanges();

      const element: HTMLElement = fixture.nativeElement;
      expect(element.querySelector('app-navigation')).toBeNull();
      expect(element.querySelector('app-footer')).toBeNull();
      expect(element.querySelectorAll('app-global-error').length).toBe(1);
      expect(element.querySelector('app-routed-page-stub')?.textContent).toBe('Routed page');
    });
  }
});
