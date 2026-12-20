import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { Navbar } from '../../shared/components/navbar/navbar';
import {  Sidebar } from '../../shared/components/sidebar/sidebar';

@Component({
  imports: [Navbar, Sidebar, RouterOutlet, Sidebar],
  selector: 'app-layout',
  styleUrl: './layout.css',
  templateUrl: './layout.html',
})
export class Layout {}
