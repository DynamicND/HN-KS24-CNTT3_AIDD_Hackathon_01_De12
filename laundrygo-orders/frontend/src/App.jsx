import { useEffect, useRef, useState } from "react";
import { createOrder, fetchCustomers, fetchHealth, fetchOrders, fetchServiceTypes, markReady, fetchOrderDetail, rescheduleOrder, pickupOrder, fetchCustomerReport } from "./api/ordersApi";

const INITIAL_FORM = {
  customerId: "1",
  serviceType: "WASH_FOLD",
  weightKg: "3",
  washDate: "2026-12-28",
};

const STATUS_LABELS = {
  RECEIVED: "Đã nhận đồ",
  READY: "Giặt xong",
  PICKED_UP: "Khách đã lấy",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;

export default function App() {
  const [today, setToday] = useState("...");
  const [serviceTypes, setServiceTypes] = useState([]);
  const [customers, setCustomers] = useState([]);
  const [orders, setOrders] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", serviceType: "", washDate: "" });
  const [banner, setBanner] = useState(null);
  const filterRef = useRef(filters);
  const refreshSequence = useRef(0);
  const [detail, setDetail] = useState(null);
  const [newWashDate, setNewWashDate] = useState("");
  const [pickup, setPickup] = useState(null);
  const [reportDates, setReportDates] = useState({ from: "", to: "" });
  const [report, setReport] = useState(null);

  async function refreshList(nextFilters = filterRef.current) {
    const requestId = ++refreshSequence.current;
    try {
      const [healthData, ordersData] = await Promise.all([fetchHealth(), fetchOrders(nextFilters)]);
      if (requestId !== refreshSequence.current) return;
      setToday(healthData.today);
      setOrders(ordersData.orders);
    } catch (err) {
      if (requestId === refreshSequence.current) setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    refreshList();
    Promise.all([fetchServiceTypes(), fetchCustomers()])
      .then(([serviceData, customerData]) => {
        setServiceTypes(serviceData.serviceTypes);
        setCustomers(customerData.customers);
      })
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const payload = { ...form, customerId: Number(form.customerId), weightKg: Number(form.weightKg) };
      const data = await createOrder(payload);
      setBanner({ type: "ok", text: `Đã tạo đơn #${data.order.id}` });
      setForm(INITIAL_FORM);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReady(id) {
    try {
      await markReady(id);
      setDetail((current) => current?.order.id === id ? null : current);
      setBanner({ type: "ok", text: `Đã giặt xong đơn #${id}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function showDetail(id) {
    try {
      const data = await fetchOrderDetail(id);
      setDetail(data);
      setPickup(null);
      setNewWashDate("");
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReschedule(event) {
    event.preventDefault();
    try {
      const data = await rescheduleOrder(detail.order.id, newWashDate);
      setDetail(data);
      setNewWashDate("");
      setBanner({ type: "ok", text: `Dời lịch thành công, phí ${money(data.fee)}` });
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handlePickup(event) {
    event.preventDefault();
    try {
      const data = await pickupOrder(pickup.id, { paymentMethod: pickup.paymentMethod, partialLoss: pickup.partialLoss });
      setBanner({ type: "ok", text: `Đã nhận đồ đơn #${pickup.id}, phí lưu kho ${money(data.order.storageFee)}, +${data.order.pointsEarned} điểm` });
      setPickup(null);
      setDetail(null);
      const customerData = await fetchCustomers();
      setCustomers(customerData.customers);
      await refreshList();
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleReport(event) {
    event.preventDefault();
    try {
      const data = await fetchCustomerReport(reportDates.from, reportDates.to);
      setReport(data.customers);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
      setReport(null);
    }
  }

  function changeFilter(field, value) {
    const next = { ...filterRef.current, [field]: value };
    filterRef.current = next;
    setFilters(next);
    refreshList(next);
  }

  return (
    <div>
      <h1>LaundryGo</h1>
      <div className="meta">Quản lý đơn giặt là · Ngày hệ thống: {today}</div>

      {banner && <div role="status" className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn giặt</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.customerId} onChange={(e) => setForm({ ...form, customerId: e.target.value })}>
            {customers.map((customer) => (
              <option key={customer.id} value={customer.id}>{customer.name} ({customer.points} điểm)</option>
            ))}
          </select>
          <select value={form.serviceType} onChange={(e) => setForm({ ...form, serviceType: e.target.value })}>
            {serviceTypes.map((service) => (
              <option key={service.id} value={service.code}>
                {service.name} ({money(service.pricePerKg)}/kg)
              </option>
            ))}
          </select>
          <label>
            Số kg <input type="number" min="1" max="20" value={form.weightKg} onChange={(e) => setForm({ ...form, weightKg: e.target.value })} />
          </label>
          <label>
            Ngày giặt <input type="date" value={form.washDate} onChange={(e) => setForm({ ...form, washDate: e.target.value })} />
          </label>
          <span />
          <button type="submit">Tạo đơn</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Lọc dịch vụ" value={filters.serviceType} onChange={(e) => changeFilter("serviceType", e.target.value)}>
            <option value="">Tất cả dịch vụ</option>
            {serviceTypes.map((service) => <option key={service.id} value={service.code}>{service.name}</option>)}
          </select>
          <label>
            Ngày giặt <input type="date" value={filters.washDate} onChange={(e) => changeFilter("washDate", e.target.value)} />
          </label>
        </div>
        <table>
          <thead>
            <tr>
              <th>ID</th><th>Khách</th><th>Dịch vụ</th><th>Số kg</th><th>Ngày giặt</th><th>Tiền giặt</th><th>Hạn lấy</th><th>Phí lưu kho</th><th>Điểm nhận</th><th>Thanh toán</th><th>Trạng thái</th><th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {orders.map((order) => (
              <tr key={order.id}>
                <td>{order.id}</td>
                <td>{order.customer?.name}</td>
                <td>{order.serviceType?.name}</td>
                <td>{order.weightKg}</td>
                <td>{order.washDate}</td>
                <td>{money(order.washFee)}</td>
                <td>{order.pickupDeadline || ""}</td>
                <td>{money(order.storageFee)}</td>
                <td>{order.pointsEarned}</td>
                <td>{order.paymentMethod === "CASH" ? "Tiền mặt" : order.paymentMethod === "CARD" ? "Thẻ" : ""}</td>
                <td>{STATUS_LABELS[order.status] || order.status}</td>
                <td className="actions">
                  {order.status === "RECEIVED" && <button onClick={() => handleReady(order.id)}>Giặt xong</button>}
                  {order.status === "READY" && <button onClick={() => { setDetail(null); setPickup({ id: order.id, paymentMethod: "", partialLoss: false }); }}>Khách lấy đồ</button>}
                  <button className="secondary" onClick={() => showDetail(order.id)}>{order.status === "RECEIVED" ? "Dời lịch / Lịch sử" : "Lịch sử"}</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {pickup && (
        <div className="card" aria-label="Lấy đồ">
          <div className="section-heading"><h3>Khách lấy đồ đơn #{pickup.id}</h3><button className="secondary" onClick={() => setPickup(null)}>Đóng</button></div>
          <form className="filter-row" onSubmit={handlePickup}>
            <label>Thanh toán <select required value={pickup.paymentMethod} onChange={(e) => setPickup({ ...pickup, paymentMethod: e.target.value })}>
              <option value="">Chọn phương thức</option><option value="CASH">Tiền mặt</option><option value="CARD">Thẻ</option>
            </select></label>
            <label><input type="checkbox" checked={pickup.partialLoss} onChange={(e) => setPickup({ ...pickup, partialLoss: e.target.checked })} /> Thất lạc một phần đồ</label>
            <button type="submit">Xác nhận lấy đồ</button>
          </form>
        </div>
      )}

      {detail && (
        <div className="card" aria-label="Chi tiết đơn">
          <div className="section-heading">
            <h3>Đơn #{detail.order.id} · Lịch sử dời lịch</h3>
            <button className="secondary" onClick={() => setDetail(null)}>Đóng</button>
          </div>
          <p>Ngày giặt: {detail.order.washDate} · Đã dời {detail.order.rescheduleCount}/2 lần · Tổng phí: {money(detail.order.rescheduleFee)}</p>
          {detail.order.status === "RECEIVED" && (
            <form className="filter-row" onSubmit={handleReschedule}>
              <label>Ngày giặt mới <input type="date" required value={newWashDate} onChange={(e) => setNewWashDate(e.target.value)} /></label>
              <button type="submit">Xác nhận dời lịch</button>
            </form>
          )}
          <table>
            <thead><tr><th>Ngày cũ</th><th>Ngày mới</th><th>Số ngày</th><th>Phí</th><th>Ngày thực hiện</th></tr></thead>
            <tbody>{detail.history.map((log) => <tr key={log.id}><td>{log.oldWashDate}</td><td>{log.newWashDate}</td><td>{log.movedDays}</td><td>{money(log.fee)}</td><td>{log.createdAt}</td></tr>)}</tbody>
          </table>
          {detail.history.length === 0 && <p>Chưa có bản ghi lịch sử.</p>}
        </div>
      )}

      <section className="card">
        <h3>Báo cáo theo khách</h3>
        <form className="filter-row" onSubmit={handleReport}>
          <label>Từ ngày <input type="date" required value={reportDates.from} onChange={(e) => setReportDates({ ...reportDates, from: e.target.value })} /></label>
          <label>Đến ngày <input type="date" required value={reportDates.to} onChange={(e) => setReportDates({ ...reportDates, to: e.target.value })} /></label>
          <button type="submit">Xem báo cáo</button>
        </form>
        {report && <table aria-label="Báo cáo khách hàng">
          <thead><tr><th>Mã khách</th><th>Tên khách</th><th>Số đơn</th><th>Số đơn trễ</th><th>Tổng tiền</th></tr></thead>
          <tbody>{report.map((row) => <tr key={row.customerId}><td>{row.customerId}</td><td>{row.customerName}</td><td>{row.orderCount}</td><td>{row.lateCount}</td><td>{money(row.totalAmount)}</td></tr>)}</tbody>
        </table>}
        {report?.length === 0 && <p>Không có đơn lấy trong khoảng này.</p>}
      </section>
    </div>
  );
}
