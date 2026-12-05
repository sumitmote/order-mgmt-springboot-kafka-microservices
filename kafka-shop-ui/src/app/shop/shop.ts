import { Component, OnDestroy, OnInit, computed, inject, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { CurrencyPipe, DatePipe } from '@angular/common';
import { AuthService } from '../auth/auth.service';

interface Product { id: number; name: string; description: string; price: number; icon: string; }
interface InventoryItem { productId: number; quantity: number; }
interface OrderLine { productId: number; productName: string; price: number; quantity: number; }
interface Order { id: string; status: string; statusReason: string | null; totalAmount: number; createdAt: string; items: OrderLine[]; }
interface AppNotification {
  id: number;
  type: string;
  orderId: string;
  message: string;
  recipientEmail?: string;
  recipientMobile?: string;
  channels?: string;
  read: boolean;
  createdAt: string;
}
interface CartLine { product: Product; quantity: number; }
interface CustomerWallet { customerName: string; balance: number; }
interface UserProfile {
  customerName: string;
  email: string;
  mobile: string;
  address: string;
  profilePicture: string;
}

@Component({
  selector: 'app-shop',
  imports: [CurrencyPipe, DatePipe],
  templateUrl: './shop.html',
  styleUrl: './shop.css'
})
export class Shop implements OnInit, OnDestroy {
  private readonly http = inject(HttpClient);
  protected readonly auth = inject(AuthService);
  private timer?: ReturnType<typeof setInterval>;

  protected readonly products = signal<Product[]>([]);
  protected readonly stock = signal<Record<number, number>>({});
  protected readonly cart = signal<CartLine[]>([]);
  protected readonly orders = signal<Order[]>([]);
  protected readonly notifications = signal<AppNotification[]>([]);
  protected readonly unread = signal(0);
  protected readonly panelOpen = signal(false);
  protected readonly customerName = signal(this.auth.username());
  protected readonly walletBalance = signal(2000);
  protected readonly message = signal<{ text: string; error: boolean } | null>(null);
  protected readonly placing = signal(false);
  protected readonly cancelling = signal<string | null>(null);

  // User Profile
  protected readonly profile = signal<UserProfile>({
    customerName: this.auth.username(),
    email: '',
    mobile: '+91 9876543210',
    address: '42 Tech Innovation Street, Pune, MH, India',
    profilePicture: ''
  });
  protected readonly profileModalOpen = signal(false);
  protected readonly profileSaving = signal(false);
  protected readonly profileMsg = signal<{ text: string; error: boolean } | null>(null);

  protected readonly editEmail = signal('');
  protected readonly editMobile = signal('');
  protected readonly editAddress = signal('');
  protected readonly editPicture = signal('');

  protected readonly cartTotal = computed(() =>
    this.cart().reduce((sum, l) => sum + l.product.price * l.quantity, 0));
  protected readonly cartCount = computed(() =>
    this.cart().reduce((sum, l) => sum + l.quantity, 0));
  protected readonly remainingBalance = computed(() =>
    this.walletBalance() - this.cartTotal());
  protected readonly hasInsufficientBalance = computed(() =>
    this.cartTotal() > this.walletBalance());

  ngOnInit(): void {
    this.http.get<Product[]>('/api/products').subscribe(p => this.products.set(p));
    this.fetchProfile();
    this.refresh();
    this.timer = setInterval(() => this.refresh(), 3000);
  }

  ngOnDestroy(): void {
    clearInterval(this.timer);
  }

  protected updateCustomerName(name: string): void {
    this.customerName.set(name);
    this.fetchWallet();
    this.fetchProfile();
  }

  private fetchProfile(): void {
    const name = this.customerName().trim();
    if (!name) return;
    this.http.get<UserProfile>(`/api/orders/profile/${encodeURIComponent(name)}`).subscribe({
      next: p => {
        this.profile.set(p);
      },
      error: () => { }
    });
  }

  protected openProfile(): void {
    const current = this.profile();
    this.editEmail.set(current.email || '');
    this.editMobile.set(current.mobile || '');
    this.editAddress.set(current.address || '');
    this.editPicture.set(current.profilePicture || '');
    this.profileMsg.set(null);
    this.profileModalOpen.set(true);
  }

  protected closeProfile(): void {
    this.profileModalOpen.set(false);
  }

  protected setPresetAvatar(avatar: string): void {
    this.editPicture.set(avatar);
  }

  protected onPictureSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    if (input.files && input.files[0]) {
      const file = input.files[0];
      const reader = new FileReader();
      reader.onload = () => {
        this.editPicture.set(reader.result as string);
      };
      reader.readAsDataURL(file);
    }
  }

  protected saveProfile(): void {
    const name = this.customerName().trim();
    if (!name || this.profileSaving()) return;
    this.profileSaving.set(true);
    const body = {
      email: this.editEmail(),
      mobile: this.editMobile(),
      address: this.editAddress(),
      profilePicture: this.editPicture()
    };
    this.http.put<UserProfile>(`/api/orders/profile/${encodeURIComponent(name)}`, body).subscribe({
      next: updated => {
        this.profile.set(updated);
        this.profileSaving.set(false);
        this.profileMsg.set({ text: 'Profile updated! Order notifications will be sent to your email & mobile.', error: false });
        setTimeout(() => this.closeProfile(), 1200);
      },
      error: err => {
        this.profileSaving.set(false);
        this.profileMsg.set({ text: err.error?.message ?? 'Failed to update profile', error: true });
      }
    });
  }

  private fetchWallet(): void {
    const name = this.customerName().trim();
    if (!name) return;
    this.http.get<CustomerWallet>(`/api/orders/wallet/${encodeURIComponent(name)}`).subscribe({
      next: w => this.walletBalance.set(w.balance),
      error: () => { }
    });
  }

  private refresh(): void {
    this.fetchWallet();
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
    if (this.hasInsufficientBalance()) {
      this.message.set({
        text: `Insufficient wallet balance! Balance: $${this.walletBalance().toFixed(2)}, Cart Total: $${this.cartTotal().toFixed(2)}`,
        error: true
      });
      return;
    }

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
        this.fetchWallet();
        setTimeout(() => this.refresh(), 800);
      },
      error: err => {
        this.message.set({ text: err.error?.message ?? 'Could not place order', error: true });
        this.placing.set(false);
        this.fetchWallet();
      }
    });
  }

  protected cancelOrder(order: Order): void {
    if (this.cancelling() || (order.status !== 'PLACED' && order.status !== 'CONFIRMED')) {
      return;
    }
    this.cancelling.set(order.id);
    this.http.post<Order>(`/api/orders/${order.id}/cancel`, {}).subscribe({
      next: cancelled => {
        this.message.set({
          text: `Order ${cancelled.id} cancelled successfully! Amount refunded to wallet.`,
          error: false
        });
        this.cancelling.set(null);
        this.fetchWallet();
        setTimeout(() => this.refresh(), 800);
      },
      error: err => {
        this.message.set({
          text: err.error?.message ?? `Failed to cancel order ${order.id}`,
          error: true
        });
        this.cancelling.set(null);
      }
    });
  }

  protected canCancel(status: string): boolean {
    return status === 'PLACED' || status === 'CONFIRMED';
  }

  protected dismissNotification(id: number, event: Event): void {
    event.stopPropagation();
    this.http.delete(`/api/notifications/${id}`).subscribe({
      next: () => {
        this.notifications.update(list => list.filter(item => item.id !== id));
      },
      error: () => {
        this.notifications.update(list => list.filter(item => item.id !== id));
      }
    });
  }

  protected clearAllNotifications(event: Event): void {
    event.stopPropagation();
    this.http.delete('/api/notifications').subscribe({
      next: () => {
        this.notifications.set([]);
        this.unread.set(0);
      },
      error: () => {
        this.notifications.set([]);
        this.unread.set(0);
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
