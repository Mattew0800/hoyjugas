import {Component, Inject, OnInit, Renderer2} from '@angular/core';
import { Router } from '@angular/router';
import {DOCUMENT} from '@angular/common';

@Component({
  selector: 'app-holidays-mode',
  standalone: true,
  imports: [],
  templateUrl: './holidays-mode.component.html',
  styleUrl: './holidays-mode.component.scss'
})
export class HolidaysModeComponent implements OnInit{
  constructor(
    private router: Router,
    @Inject(DOCUMENT) private document: Document,
    private renderer: Renderer2,
    ) {}

  goToHome(): void {
    this.router.navigate(['/home']);
  }

  ngOnInit() {
    //this.meta.updateTag({ name: 'theme-color', content: '#181b16' });
    this.renderer.setStyle(this.document.body, 'background-color', '#CEA764');
  }
}
