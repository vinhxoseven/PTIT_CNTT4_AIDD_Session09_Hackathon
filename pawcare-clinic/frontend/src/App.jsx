import { useEffect, useState } from "react";

const INITIAL_FORM = {
  petName: "",
  ownerName: "",
  kennelType: "SMALL",
  checkInDate: "2026-12-24",
  nights: 2,
};

function formatVnd(amount) {
  return Number(amount || 0).toLocaleString("vi-VN") + " đ";
}

async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Lỗi HTTP ${res.status}`);
  }
  return data;
}

export default function App() {
  const [today, setToday] = useState("...");
  const [stays, setStays] = useState([]);
  const [form, setForm] = useState(INITIAL_FORM);
  const [statusFilter, setStatusFilter] = useState("");
  const [petNameFilter, setPetNameFilter] = useState("");
  const [reportDate, setReportDate] = useState("2026-12-26");
  const [report, setReport] = useState(null);
  const [banner, setBanner] = useState(null);

  // Active action panels
  const [rescheduleTarget, setRescheduleTarget] = useState(null);
  const [rescheduleDate, setRescheduleDate] = useState("");
  const [completeTarget, setCompleteTarget] = useState(null);
  const [voucherCode, setVoucherCode] = useState("");
  const [historyPanel, setHistoryPanel] = useState(null);

  async function loadStays(pet = petNameFilter, status = statusFilter) {
    try {
      const params = new URLSearchParams();
      if (pet.trim()) params.set("petName", pet);
      if (status) params.set("status", status);
      const query = params.toString() ? `?${params.toString()}` : "";
      const res = await fetch(`/api/stays${query}`);
      const data = await parseResponse(res);
      setStays(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function loadReport(date = reportDate) {
    try {
      const res = await fetch(`/api/reports/daily?date=${encodeURIComponent(date)}`);
      const data = await parseResponse(res);
      setReport(data);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  useEffect(() => {
    fetch("/api/health")
      .then((res) => res.json())
      .then((data) => {
        setToday(data.today || "2026-12-20");
        loadStays("", "");
        loadReport("2026-12-26");
      })
      .catch(() =>
        setBanner({ type: "err", text: "Chưa kết nối được Backend tại cổng 8080." })
      );
  }, []);

  async function handleCreate(e) {
    e.preventDefault();
    try {
      const res = await fetch("/api/stays", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          ...form,
          nights: Number(form.nights),
        }),
      });
      const created = await parseResponse(res);
      setBanner({
        type: "ok",
        text: `Đã tạo đơn #${created.id} cho ${created.petName} (${formatVnd(created.totalPrice)}).`,
      });
      setForm(INITIAL_FORM);
      await loadStays();
      if (report && report.date === created.checkInDate) {
        await loadReport(report.date);
      }
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCancel(stay) {
    try {
      const res = await fetch(`/api/stays/${stay.id}/cancel`, { method: "POST" });
      await parseResponse(res);
      setBanner({ type: "ok", text: `Đã huỷ đơn #${stay.id} (${stay.petName}).` });
      await loadStays();
      if (report) await loadReport(report.date);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleRescheduleSubmit(e) {
    e.preventDefault();
    if (!rescheduleTarget) return;
    try {
      const res = await fetch(`/api/stays/${rescheduleTarget.id}/reschedule`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ newDate: rescheduleDate }),
      });
      const data = await parseResponse(res);
      setBanner({
        type: "ok",
        text: `Đã đổi lịch đơn #${data.stay.id} sang ${data.stay.checkInDate}. Phí đổi: ${formatVnd(data.fee)} (trước ${data.daysBefore} ngày).`,
      });
      setHistoryPanel({ stay: data.stay, logs: data.history });
      setRescheduleTarget(null);
      setRescheduleDate("");
      await loadStays();
      if (report) await loadReport(report.date);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleViewHistory(stay) {
    try {
      const res = await fetch(`/api/stays/${stay.id}/reschedule-logs`);
      const logs = await parseResponse(res);
      setHistoryPanel({ stay, logs });
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleCompleteSubmit(e) {
    e.preventDefault();
    if (!completeTarget) return;
    try {
      const res = await fetch(`/api/stays/${completeTarget.id}/complete`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ voucherCode: voucherCode.trim() || null }),
      });
      const updated = await parseResponse(res);
      setBanner({
        type: "ok",
        text: `Đã hoàn tất đơn #${updated.id}. Giảm giá: ${formatVnd(updated.discountAmount)}, Thanh toán cuối: ${formatVnd(updated.finalPrice)}.`,
      });
      setCompleteTarget(null);
      setVoucherCode("");
      await loadStays();
      if (report) await loadReport(report.date);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  return (
    <div>
      <h1>PawCare - Quản lý lịch lưu trú thú cưng</h1>
      <div className="meta">Ngày hệ thống (TODAY): {today}</div>

      {banner && <div className={`banner ${banner.type}`}>{banner.text}</div>}

      <div className="card">
        <h3>Tạo đơn lưu trú mới</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <input
            placeholder="Tên thú cưng"
            value={form.petName}
            onChange={(e) => setForm({ ...form, petName: e.target.value })}
            required
          />
          <input
            placeholder="Tên chủ nuôi"
            value={form.ownerName}
            onChange={(e) => setForm({ ...form, ownerName: e.target.value })}
            required
          />
          <select
            value={form.kennelType}
            onChange={(e) => setForm({ ...form, kennelType: e.target.value })}
          >
            <option value="SMALL">Chuồng SMALL (200.000/đêm)</option>
            <option value="LARGE">Chuồng LARGE (250.000/đêm)</option>
          </select>
          <input
            type="date"
            value={form.checkInDate}
            onChange={(e) => setForm({ ...form, checkInDate: e.target.value })}
            required
          />
          <input
            type="number"
            min="1"
            max="30"
            value={form.nights}
            onChange={(e) => setForm({ ...form, nights: e.target.value })}
            required
          />
          <button type="submit">Đặt lịch</button>
        </form>
      </div>

      <div className="card">
        <h3>Danh sách đơn lưu trú</h3>
        <div className="filter-row">
          <input
            placeholder="Tìm theo tên thú cưng..."
            value={petNameFilter}
            onChange={(e) => setPetNameFilter(e.target.value)}
          />
          <select value={statusFilter} onChange={(e) => setStatusFilter(e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            <option value="BOOKED">BOOKED</option>
            <option value="CANCELLED">CANCELLED</option>
            <option value="COMPLETED">COMPLETED</option>
          </select>
          <button type="button" onClick={() => loadStays()}>
            Lọc
          </button>
          <button
            type="button"
            className="secondary"
            onClick={() => {
              setPetNameFilter("");
              setStatusFilter("");
              loadStays("", "");
            }}
          >
            Đặt lại
          </button>
        </div>

        <table>
          <thead>
            <tr>
              <th>ID</th>
              <th>Thú cưng</th>
              <th>Chủ nuôi</th>
              <th>Chuồng</th>
              <th>Ngày nhận</th>
              <th>Số đêm</th>
              <th>Tổng tiền</th>
              <th>Phí đổi</th>
              <th>Số lần đổi</th>
              <th>Trạng thái</th>
              <th>Thao tác</th>
            </tr>
          </thead>
          <tbody>
            {stays.length === 0 ? (
              <tr>
                <td colSpan="11">Không có đơn lưu trú phù hợp.</td>
              </tr>
            ) : (
              stays.map((stay) => (
                <tr key={stay.id}>
                  <td>#{stay.id}</td>
                  <td>{stay.petName}</td>
                  <td>{stay.ownerName}</td>
                  <td>{stay.kennelType}</td>
                  <td>{stay.checkInDate}</td>
                  <td>{stay.nights}</td>
                  <td>
                    {formatVnd(stay.totalPrice)}
                    {stay.discountAmount > 0 && (
                      <div className="subtext">
                        -{formatVnd(stay.discountAmount)} ({stay.voucherCode}) →{" "}
                        <strong>{formatVnd(stay.finalPrice)}</strong>
                      </div>
                    )}
                  </td>
                  <td>{formatVnd(stay.totalFee)}</td>
                  <td>{stay.rescheduleCount || 0}</td>
                  <td>
                    <span className={`badge ${stay.status.toLowerCase()}`}>{stay.status}</span>
                  </td>
                  <td className="actions-cell">
                    {stay.status === "BOOKED" && (
                      <>
                        <button
                          type="button"
                          className="secondary"
                          onClick={() => {
                            setRescheduleTarget(stay);
                            setRescheduleDate(stay.checkInDate);
                            setCompleteTarget(null);
                          }}
                        >
                          Đổi lịch
                        </button>
                        <button
                          type="button"
                          className="success"
                          onClick={() => {
                            setCompleteTarget(stay);
                            setVoucherCode("");
                            setRescheduleTarget(null);
                          }}
                        >
                          Hoàn tất
                        </button>
                        <button type="button" onClick={() => handleCancel(stay)}>
                          Huỷ
                        </button>
                      </>
                    )}
                    {(stay.rescheduleCount || 0) > 0 && (
                      <button
                        type="button"
                        className="secondary"
                        onClick={() => handleViewHistory(stay)}
                      >
                        Lịch sử
                      </button>
                    )}
                  </td>
                </tr>
              ))
            )}
          </tbody>
        </table>

        {rescheduleTarget && (
          <form className="inline-panel" onSubmit={handleRescheduleSubmit}>
            <strong>
              Đổi ngày nhận chuồng cho đơn #{rescheduleTarget.id} ({rescheduleTarget.petName} – ngày
              hiện tại: {rescheduleTarget.checkInDate}):
            </strong>
            <div className="filter-row">
              <input
                type="date"
                value={rescheduleDate}
                onChange={(e) => setRescheduleDate(e.target.value)}
                required
              />
              <button type="submit">Xác nhận đổi lịch</button>
              <button
                type="button"
                className="secondary"
                onClick={() => setRescheduleTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {completeTarget && (
          <form className="inline-panel" onSubmit={handleCompleteSubmit}>
            <strong>
              Hoàn tất đơn #{completeTarget.id} ({completeTarget.petName} – {completeTarget.nights}{" "}
              đêm):
            </strong>
            <div className="filter-row">
              <input
                placeholder="Mã giảm giá (vd: PAW10, để trống nếu không dùng)"
                value={voucherCode}
                onChange={(e) => setVoucherCode(e.target.value)}
              />
              <button type="submit" className="success">
                Xác nhận hoàn tất
              </button>
              <button
                type="button"
                className="secondary"
                onClick={() => setCompleteTarget(null)}
              >
                Đóng
              </button>
            </div>
          </form>
        )}

        {historyPanel && (
          <div className="inline-panel">
            <div className="panel-header">
              <strong>
                Lịch sử đổi lịch – Đơn #{historyPanel.stay.id} ({historyPanel.stay.petName})
              </strong>
              <button
                type="button"
                className="secondary"
                onClick={() => setHistoryPanel(null)}
              >
                Đóng
              </button>
            </div>
            {historyPanel.logs.length === 0 ? (
              <p>Chưa có lịch sử đổi lịch.</p>
            ) : (
              <table>
                <thead>
                  <tr>
                    <th>Lần</th>
                    <th>Ngày cũ</th>
                    <th>Ngày mới</th>
                    <th>Trước (ngày)</th>
                    <th>Phí đổi</th>
                  </tr>
                </thead>
                <tbody>
                  {historyPanel.logs.map((log, idx) => (
                    <tr key={log.id}>
                      <td>#{idx + 1}</td>
                      <td>{log.oldDate}</td>
                      <td>{log.newDate}</td>
                      <td>{log.daysBefore}</td>
                      <td>{formatVnd(log.fee)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            )}
          </div>
        )}
      </div>

      <div className="card">
        <h3>Báo cáo công suất và doanh thu theo ngày</h3>
        <div className="filter-row">
          <input
            type="date"
            value={reportDate}
            onChange={(e) => setReportDate(e.target.value)}
          />
          <button type="button" onClick={() => loadReport(reportDate)}>
            Xem báo cáo
          </button>
        </div>
        {report && (
          <div className="report-grid">
            <div className="report-box">
              <div className="report-label">Chuồng SMALL ({report.date})</div>
              <div className="report-value">
                {report.small.bookedCount} / {report.small.maxCapacity} đã đặt
              </div>
              <div className="subtext">Còn trống: {report.small.availableSlots}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Chuồng LARGE ({report.date})</div>
              <div className="report-value">
                {report.large.bookedCount} / {report.large.maxCapacity} đã đặt
              </div>
              <div className="subtext">Còn trống: {report.large.availableSlots}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Doanh thu dự kiến (BOOKED)</div>
              <div className="report-value">{formatVnd(report.projectedRevenue)}</div>
              <div className="subtext">Số đơn BOOKED: {report.totalBookedStays}</div>
            </div>
            <div className="report-box">
              <div className="report-label">Doanh thu hoàn tất (COMPLETED)</div>
              <div className="report-value">{formatVnd(report.completedRevenue)}</div>
              <div className="subtext">
                Hoàn tất: {report.totalCompletedStays} | Huỷ: {report.totalCancelledStays}
              </div>
            </div>
            <div className="report-box">
              <div className="report-label">Tổng doanh thu ngày</div>
              <div className="report-value">{formatVnd(report.totalRevenue)}</div>
              <div className="subtext">
                Phí đổi: {formatVnd(report.totalRescheduleFees)} | Giảm giá:{" "}
                {formatVnd(report.totalDiscounts)}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
