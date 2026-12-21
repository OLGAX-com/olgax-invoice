
import { useEffect, useState } from 'react';
import type { FormEvent } from 'react';

import {
    SectionHeading,
    Button,
    Input,
    Feedback,
    Badge,
} from '../components/ui';

import api from '../lib/axios';

interface CheckoutResponse {
    orderId: string;
    checkoutUrl: string;
    fields: Record<string, string>;
}

interface PaymentStatus {
    orderId: string;
    invoiceId: number;
    amount: number;
    currency: string;
    status: string;
    paymentId: number | null;
}

const organizationId = 1;

const money = (amount: number) =>
    new Intl.NumberFormat('en-LK', {
        style: 'currency',
        currency: 'LKR',
    }).format(amount);

export default function OnlineCheckoutPage() {
    const [invoiceId, setInvoiceId] = useState('');
    const [clientId, setClientId] = useState('');
    const [amount, setAmount] = useState('');

    const [firstName, setFirstName] = useState('');
    const [lastName, setLastName] = useState('');
    const [email, setEmail] = useState('');
    const [phone, setPhone] = useState('');
    const [address, setAddress] = useState('');
    const [city, setCity] = useState('');

    const [loading, setLoading] = useState(false);
    const [checking, setChecking] = useState(false);
    const [error, setError] = useState('');

    const [orderId, setOrderId] = useState(
        () =>
            new URLSearchParams(window.location.search).get('orderId') ||
            sessionStorage.getItem('olgax-payhere-order') ||
            '',
    );

    const [paymentStatus, setPaymentStatus] =
        useState<PaymentStatus | null>(null);

    async function startCheckout(
        event: FormEvent<HTMLFormElement>,
    ) {
        event.preventDefault();
        setError('');

        if (
            !Number.isSafeInteger(Number(invoiceId)) ||
            Number(invoiceId) <= 0 ||
            !Number.isSafeInteger(Number(clientId)) ||
            Number(clientId) <= 0 ||
            !Number.isFinite(Number(amount)) ||
            Number(amount) <= 0
        ) {
            setError('Enter valid invoice, client and payment details.');
            return;
        }

        setLoading(true);

        try {
            const response = await api.post<CheckoutResponse>(
                '/gateway/payhere/checkout',
                {
                    organizationId,
                    invoiceId: Number(invoiceId),
                    clientId: Number(clientId),
                    amount: Number(amount),
                    firstName: firstName.trim(),
                    lastName: lastName.trim(),
                    email: email.trim(),
                    phone: phone.trim(),
                    address: address.trim(),
                    city: city.trim(),
                },
            );

            const checkout = response.data;

            if (
                checkout.checkoutUrl !==
                'https://sandbox.payhere.lk/pay/checkout'
            ) {
                throw new Error('Invalid sandbox checkout URL.');
            }

            sessionStorage.setItem(
                'olgax-payhere-order',
                checkout.orderId,
            );

            setOrderId(checkout.orderId);
            setPaymentStatus(null);

            const form = document.createElement('form');

            form.method = 'POST';
            form.action = checkout.checkoutUrl;

            Object.entries(checkout.fields).forEach(
                ([name, value]) => {
                    const input = document.createElement('input');

                    input.type = 'hidden';
                    input.name = name;
                    input.value = String(value);

                    form.appendChild(input);
                },
            );

            document.body.appendChild(form);
            form.submit();

        } catch (error) {
            const e = error as {
                message?: string;
                response?: { data?: { message?: string } };
            };

            setError(
                e.response?.data?.message ||
                e.message ||
                'Unable to start checkout.',
            );
        } finally {
            setLoading(false);
        }
    }

    async function checkStatus() {
        if (!orderId.trim()) {
            setError('Enter an order ID.');
            return;
        }

        setChecking(true);
        setError('');
        setPaymentStatus(null);

        try {
            const response = await api.get<PaymentStatus>(
                `/gateway/payhere/status/${encodeURIComponent(orderId.trim())}`,
                { params: { organizationId } },
            );

            setPaymentStatus(response.data);

        } catch (error) {
            const e = error as {
                response?: { data?: { message?: string } };
            };

            setError(
                e.response?.data?.message ||
                'Unable to verify payment status.',
            );
        } finally {
            setChecking(false);
        }
    }

    useEffect(() => {
        const returnedOrderId =
            new URLSearchParams(window.location.search).get('orderId');

        if (returnedOrderId) {
            void checkStatus();
        }
    }, []);

    async function downloadReceipt() {
        if (
            paymentStatus?.status !== 'SUCCESS' ||
            !paymentStatus.paymentId
        ) {
            return;
        }

        setError('');

        try {
            const response = await api.get(
                `/payments/${paymentStatus.paymentId}/receipt`,
                {
                    params: { organizationId },
                    responseType: 'blob',
                },
            );

            const url = URL.createObjectURL(
                new Blob([response.data], {
                    type: 'application/pdf',
                }),
            );

            const link = document.createElement('a');

            link.href = url;
            link.download =
                `payment-receipt-${paymentStatus.paymentId}.pdf`;

            document.body.appendChild(link);
            link.click();
            link.remove();

            window.setTimeout(
                () => URL.revokeObjectURL(url),
                1000,
            );

        } catch {
            setError('Unable to download payment receipt.');
        }
    }

    function fillDemoDetails() {
        setInvoiceId('601');
        setClientId('1');
        setAmount('5000.00');
        setFirstName('Demo');
        setLastName('Customer');
        setEmail('demo@example.com');
        setPhone('0771234567');
        setAddress('Demo Address');
        setCity('Colombo');
    }

    return (
        <div className="space-y-6">
            <SectionHeading
                title="Online Checkout"
                subtitle="Test online invoice payments using PayHere Sandbox."
                action={
                    <Button
                        variant="secondary"
                        onClick={fillDemoDetails}
                    >
                        Fill Demo Details
                    </Button>
                }
            />

            <div className="rounded-xl border border-border p-4">
                <Badge label="SANDBOX MODE" status="warning" />

                <p className="mt-2 text-sm">
                    This is a test payment environment.
                    No real money will be charged.
                    Use demo customer details only.
                </p>
            </div>

            {error && (
                <Feedback type="error" message={error} />
            )}

            <div className="grid grid-cols-1 gap-6 xl:grid-cols-2">
                <form
                    onSubmit={startCheckout}
                    className="rounded-xl border border-border p-5 space-y-4"
                >
                    <h2 className="text-lg font-semibold">
                        Invoice Details
                    </h2>

                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <Input
                            label="Invoice ID"
                            type="number"
                            min="1"
                            step="1"
                            value={invoiceId}
                            onChange={(e) => setInvoiceId(e.target.value)}
                            required
                        />

                        <Input
                            label="Client ID"
                            type="number"
                            min="1"
                            step="1"
                            value={clientId}
                            onChange={(e) => setClientId(e.target.value)}
                            required
                        />
                    </div>

                    <Input
                        label="Payment Amount (LKR)"
                        type="number"
                        min="0.01"
                        step="0.01"
                        value={amount}
                        onChange={(e) => setAmount(e.target.value)}
                        required
                    />

                    <h2 className="text-lg font-semibold pt-3">
                        Customer Details
                    </h2>

                    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
                        <Input
                            label="First Name"
                            value={firstName}
                            maxLength={100}
                            onChange={(e) => setFirstName(e.target.value)}
                            required
                        />

                        <Input
                            label="Last Name"
                            value={lastName}
                            maxLength={100}
                            onChange={(e) => setLastName(e.target.value)}
                            required
                        />
                    </div>

                    <Input
                        label="Email"
                        type="email"
                        value={email}
                        onChange={(e) => setEmail(e.target.value)}
                        required
                    />

                    <Input
                        label="Phone"
                        type="tel"
                        maxLength={30}
                        value={phone}
                        onChange={(e) => setPhone(e.target.value)}
                        required
                    />

                    <Input
                        label="Address"
                        value={address}
                        maxLength={255}
                        onChange={(e) => setAddress(e.target.value)}
                        required
                    />

                    <Input
                        label="City"
                        value={city}
                        maxLength={100}
                        onChange={(e) => setCity(e.target.value)}
                        required
                    />

                    <div className="rounded-lg border border-border p-4">
                        <p className="text-sm">Total Payment</p>

                        <p className="text-2xl font-bold">
                            {money(Number(amount) || 0)}
                        </p>
                    </div>

                    <Button type="submit" disabled={loading}>
                        {loading
                            ? 'Opening PayHere...'
                            : 'Pay Now with PayHere'}
                    </Button>
                </form>

                <div className="space-y-4">
                    <div className="rounded-xl border border-border p-5 space-y-4">
                        <h2 className="text-lg font-semibold">
                            Verify Payment Status
                        </h2>

                        <p className="text-sm">
                            Check the payment status confirmed by the backend.
                            Returning from checkout alone does not confirm payment.
                        </p>

                        <Input
                            label="Order ID"
                            value={orderId}
                            onChange={(e) => {
                                setOrderId(e.target.value);
                                setPaymentStatus(null);
                            }}
                            placeholder="OLGAX-..."
                        />

                        <Button
                            variant="secondary"
                            disabled={checking}
                            onClick={() => void checkStatus()}
                        >
                            {checking ? 'Checking...' : 'Check Status'}
                        </Button>

                        {paymentStatus && (
                            <div className="rounded-lg border border-border p-4 space-y-3">
                                <Badge
                                    label={paymentStatus.status}
                                    status={
                                        paymentStatus.status === 'SUCCESS'
                                            ? 'success'
                                            : paymentStatus.status === 'PENDING'
                                                ? 'warning'
                                                : 'error'
                                    }
                                />

                                <p className="break-all">
                                    Order: {paymentStatus.orderId}
                                </p>

                                <p>
                                    Invoice: #{paymentStatus.invoiceId}
                                </p>

                                <p>
                                    Amount: {money(paymentStatus.amount)}
                                </p>

                                {paymentStatus.status === 'SUCCESS' && (
                                    <>
                                        <Feedback
                                            type="success"
                                            message="Payment verified successfully."
                                        />

                                        <Button
                                            variant="secondary"
                                            disabled={!paymentStatus.paymentId}
                                            onClick={() => void downloadReceipt()}
                                        >
                                            Download PDF Receipt
                                        </Button>
                                    </>
                                )}

                                {paymentStatus.status === 'PENDING' && (
                                    <p className="text-sm">
                                        Awaiting payment confirmation.
                                        Check the status again shortly.
                                    </p>
                                )}
                            </div>
                        )}
                    </div>

                    <div className="rounded-xl border border-border p-5 space-y-3">
                        <h2 className="font-semibold">
                            Payment Process
                        </h2>

                        <p>1. Enter invoice and customer details.</p>
                        <p>2. Continue to PayHere Sandbox.</p>
                        <p>3. Complete a test payment.</p>
                        <p>4. Backend verifies the notification.</p>
                        <p>5. Check payment status and download receipt.</p>
                    </div>
                </div>
            </div>
        </div>
    );
}
