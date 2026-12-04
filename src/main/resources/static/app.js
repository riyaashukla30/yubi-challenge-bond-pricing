const el = id => document.getElementById(id);
const percent = id => Number(el(id).value) / 100;

// Reads "a, b" lines from a text area.
function pairs(id) {
  return el(id).value.split("\n")
    .map(line => line.trim())
    .filter(line => line)
    .map(line => line.split(",").map(part => part.trim()));
}

function bond() {
  const repayments = {};
  for (const [date, amount] of pairs("repayments")) repayments[date] = Number(amount);
  return {
    issueDate: el("issueDate").value,
    maturityDate: el("maturityDate").value,
    couponRate: percent("coupon"),
    frequency: Number(el("frequency").value),
    dayCount: el("dayCount").value,
    businessDay: el("businessDay").value,
    repayments
  };
}

async function post(url, body) {
  const response = await fetch(url, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(body)
  });
  const data = await response.json();
  if (!response.ok) throw new Error(data.error || "Request failed");
  return data;
}

// Runs an action, disables the button meanwhile and shows any error.
function onClick(id, action) {
  el(id).addEventListener("click", async () => {
    el("error").textContent = "";
    el(id).disabled = true;
    try {
      await action();
    } catch (e) {
      el("error").textContent = e.message;
    } finally {
      el(id).disabled = false;
    }
  });
}

document.querySelectorAll(".tabs button").forEach(button => {
  button.addEventListener("click", () => {
    document.querySelectorAll(".tabs button").forEach(b => b.classList.toggle("active", b === button));
    document.querySelectorAll(".tab").forEach(tab => tab.hidden = tab.id !== "tab-" + button.dataset.tab);
    el("terms").hidden = button.dataset.tab === "demand";
    el("error").textContent = "";
  });
});

onClick("priceButton", async () => {
  el("priceResult").hidden = true;
  const terms = bond();
  const settlement = el("settlement").value;
  const marketYield = percent("yield");

  // Yields around the market yield, priced in one batch call.
  const requests = [];
  for (let step = -8; step <= 8; step++) {
    const y = Math.max(0, marketYield + step * 0.005);
    requests.push({ id: String(step), bond: terms, settlement, yield: y });
  }

  const [result, flows, curve] = await Promise.all([
    post("/api/price", { bond: terms, settlement, yield: marketYield }),
    post("/api/cashflows", terms),
    post("/api/price/batch", requests)
  ]);

  el("priceResult").hidden = false;
  showCards(result);
  showFlows(flows, settlement);
  drawChart(curve.filter(item => item.result), result);
});

// Counts a number up from zero to its value.
function countUp(node, target, digits) {
  const start = performance.now();
  function frame(now) {
    const progress = Math.min(1, Math.max(0, (now - start) / 600));
    node.textContent = (target * (1 - Math.pow(1 - progress, 3))).toFixed(digits);
    if (progress < 1) requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
}

function showCards(r) {
  const cards = [
    ["Clean price", r.cleanPrice, 4],
    ["Accrued interest", r.accruedInterest, 4],
    ["Dirty price", r.dirtyPrice, 4],
    ["Macaulay duration (years)", r.macaulayDuration, 3],
    ["Modified duration", r.modifiedDuration, 3],
    ["Convexity", r.convexity, 3],
    ["DV01", r.dv01, 5],
    ["Yield (%)", r.yield * 100, 3]
  ];
  el("cards").innerHTML = cards
    .map(([name], i) => `<div class="card" style="animation-delay:${i * 60}ms"><span>${name}</span><strong></strong></div>`)
    .join("");
  el("cards").querySelectorAll("strong").forEach((node, i) => countUp(node, cards[i][1], cards[i][2]));
}

function showFlows(flows, settlement) {
  const head = "<thead><tr><th>Period end</th><th>Payment date</th><th>Outstanding</th><th>Coupon</th><th>Principal</th><th>Total</th></tr></thead>";
  el("flows").innerHTML = head + "<tbody>" + flows.map(f => `
    <tr class="${f.accrualEnd <= settlement ? "paid" : ""}">
      <td>${f.accrualEnd}</td><td>${f.paymentDate}</td><td>${f.outstanding.toFixed(2)}</td>
      <td>${f.coupon.toFixed(4)}</td><td>${f.principal.toFixed(2)}</td>
      <td>${(f.coupon + f.principal).toFixed(4)}</td>
    </tr>`).join("") + "</tbody>";
}

function drawChart(points, current) {
  const xs = points.map(p => p.result.yield * 100);
  const ys = points.map(p => p.result.cleanPrice);
  const minX = Math.min(...xs), maxX = Math.max(...xs);
  const minY = Math.min(...ys), maxY = Math.max(...ys);
  const x = v => 60 + (v - minX) / (maxX - minX || 1) * 560;
  const y = v => 240 - (v - minY) / (maxY - minY || 1) * 220;
  const line = xs.map((v, i) => `${x(v)},${y(ys[i])}`).join(" ");

  el("chart").innerHTML = `
    <path d="M60 20 V240 H620" fill="none" stroke="#e4dcf6"/>
    <polyline class="curve-line" pathLength="1" points="${line}" fill="none" stroke="#8e6fd8" stroke-width="3"/>
    <circle cx="${x(current.yield * 100)}" cy="${y(current.cleanPrice)}" r="6" fill="#f08a5d"/>
    <text x="52" y="24" text-anchor="end">${maxY.toFixed(1)}</text>
    <text x="52" y="244" text-anchor="end">${minY.toFixed(1)}</text>
    <text x="60" y="260">${minX.toFixed(1)}%</text>
    <text x="620" y="260" text-anchor="end">${maxX.toFixed(1)}%</text>
    <text x="340" y="282" text-anchor="middle">Yield (orange dot: your input)</text>`;
}

onClick("yieldButton", async () => {
  el("yieldResult").textContent = "";
  const data = await post("/api/yield", {
    bond: bond(),
    settlement: el("settlement").value,
    cleanPrice: Number(el("cleanPrice").value)
  });
  el("yieldResult").textContent = "Yield: " + (data.yield * 100).toFixed(4) + "%";
});

onClick("curveButton", async () => {
  el("curveResult").textContent = "";
  const zeroRates = {};
  for (const [years, rate] of pairs("curve")) zeroRates[years] = Number(rate) / 100;
  const data = await post("/api/curve-price", {
    bond: bond(),
    settlement: el("settlement").value,
    zeroRates,
    spread: Number(el("spread").value) / 10000
  });
  el("curveResult").textContent = "Dirty price: " + data.dirtyPrice.toFixed(4);
});

onClick("demandButton", async () => {
  el("demandResult").textContent = "";
  const data = pairs("observations").map(([price, quantity]) => ({ price: Number(price), quantity: Number(quantity) }));
  const r = await post("/api/elasticity", data);
  el("demandResult").textContent = `Elasticity ${r.elasticity.toFixed(3)}, R squared ${r.rSquared.toFixed(3)}`;
});
