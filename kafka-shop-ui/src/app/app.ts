import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { CurrencyPipe, DatePipe } from '@angular/common';

interface Product { id: number; name: string; description: string; price: number; icon: string; }
interface InventoryItem { productId: number; quantity: number; }
interface OrderLine { productId: number; productName: string; price: number; quantity: number; }
interface Order { id: string; status: string; statusReason: string | null; totalAmount: number; createdAt: string; items: OrderLine[]; }
interface AppNotification { id: number; type: string; orderId: string; message: string; read: boolean; createdAt: string; }
interface CartLine { product: Product; quantity: number; }

@Component({
  selector: 'app-root',
  imports: [CurrencyPipe, DatePipe],
  templateUrl: './app.html',
  styleUrl: './app.css'
})
export class App implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);
  private timer?: ReturnType<typeof setInterval>;

  protected readonly products = signal<Product[]>([]);
  protected readonly stock = signal<Record<number, number>>({});
  protected readonly cart = signal<CartLine[]>([]);
  protected readonly orders = signal<Order[]>([]);
  protected readonly notifications = signal<AppNotification[]>([]);
  protected readonly unread = signal(0);
  protected readonly panelOpen = signal(false);
  protected readonly customerName = signal('Sumit');
  protected readonly message = signal<{ text: string; error: boolean } | null>(null);
  protected readonly placing = signal(false);

  protected readonly cartTotal = computed(() =>
    this.cart().reduce((sum, l) => sum + l.product.price * l.quantity, 0));
  protected readonly cartCount = computed(() =>
    this.cart().reduce((sum, l) => sum + l.quantity, 0));

  ngOnInit(): void {
    this.http.get<Product[]>('/api/products').subscribe(p => this.products.set(p));
    this.refresh();
    this.timer = setInterval(() => this.refresh(), 3000);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  private refresh(): void {
    this.http.get<InventoryItem[]>('/api/inventory').subscribe({
      next: items => this.stock.set(Object.fromEntries(items.map(i => [i.productId, i.quantity]))),
      error: () => { }
    });
    this.http.get<AppNotification[]>('/api/notifications').subscribe({
      next: n => this.notifications.set(n),
      error: () => { }
    });
    this.http.get<{ count: number }>('/api/notifications/unread-count').subscribe({
      next: r => this.unread.set(this.panelOpen() ? 0 : r.count),
      error: () => { }
    });
    this.http.get<Order[]>('/api/orders').subscribe({
      next: o => this.orders.set(o),
      error: () => { }
    });
  }

  protected stockOf(p: Product): number | undefined {
    return this.stock()[p.id];
  }

  protected add(p: Product): void {
    const available = this.stockOf(p) ?? 0;
    this.cart.update(lines => {
      const existing = lines.find(l => l.product.id === p.id);
      if (existing) {
        if (existing.quantity >= available) { return lines; }
        return lines.map(l => l.product.id === p.id ? { ...l, quantity: l.quantity + 1 } : l);
      }
      return available > 0 ? [...lines, { product: p, quantity: 1 }] : lines;
    });
  }

  protected change(line: CartLine, delta: number): void {
    const available = this.stockOf(line.product) ?? 0;
    this.cart.update(lines => lines
      .map(l => l.product.id === line.product.id ? { ...l, quantity: Math.min(l.quantity + delta, available) } : l)
      .filter(l => l.quantity > 0));
  }

  protected placeOrder(): void {
    if (this.cart().length === 0 || this.placing()) { return; }
    this.placing.set(true);
    const body = {
      customerName: this.customerName(),
      items: this.cart().map(l => ({ productId: l.product.id, quantity: l.quantity }))
    };
    this.http.post<Order>('/api/orders', body).subscribe({
      next: order => {
        this.message.set({ text: `Order placed! Your order id is ${order.id}`, error: false });
        this.cart.set([]);
        this.placing.set(false);
        setTimeout(() => this.refresh(), 800);
      },
      error: err => {
        this.message.set({ text: err.error?.message ?? 'Could not place order', error: true });
        this.placing.set(false);
      }
    });
  }

  protected togglePanel(): void {
    const opening = !this.panelOpen();
    this.panelOpen.set(opening);
    if (opening && this.unread() > 0) {
      this.http.put('/api/notifications/read-all', {}).subscribe(() => this.unread.set(0));
    }
  }
}
