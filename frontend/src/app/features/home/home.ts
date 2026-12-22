import { Component } from '@angular/core';
import { Travels } from '../../shared/components/travels/travels';

@Component({
  imports: [Travels],
  selector: 'app-home',
  styleUrl: './home.css',
  templateUrl: './home.html',
})
export class Home {
}
