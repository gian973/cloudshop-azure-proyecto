export interface Page<T> { content: T[]; totalElements: number; totalPages: number; number: number }
export interface Product { id: number; categoryId: number; categoryName: string; name: string; description: string; sku: string; price: number; stock: number; imageUrl: string | null; createdAt: string }
export interface Category { id: number; name: string; slug: string }
export interface User { id: number; fullName: string; email: string; role: 'ADMIN' | 'CLIENTE' }
export interface CartItem { id: number; productId: number; productName: string; sku: string; imageUrl: string | null; unitPrice: number; quantity: number; subtotal: number }
export interface Cart { items: CartItem[]; total: number }
export interface Review { id: number; userName: string; rating: number; comment: string; verifiedPurchase: boolean; createdAt: string }
export interface Address { id: number; alias: string; street: string; district: string; city: string; department: string; defaultAddress: boolean }
export interface Order { id: number; orderNumber: string; total: number; discountAmount: number; status: string; deliveryAddress: string }
export interface ShopConfig { currency: string; demoPaymentEnabled: boolean }
