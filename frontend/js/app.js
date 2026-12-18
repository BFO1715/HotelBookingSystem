import { setupAccount } from './account.js';
import { checkRoom } from './api.js';

const locations = [
  'Aberdeen','Arbroath','Aviemore','Ayr','Cupar','Dumfries','Dundee','Dunfermline',
  'Edinburgh','Elgin','Falkirk','Forfar','Fort William','Galashiels','Glasgow',
  'Glenrothes','Inverness','Kilmarnock','Kirkcaldy','Livingston','Montrose','Oban',
  'Paisley','Perth','Peterhead','Pitlochry','St Andrews','Stirling','Thurso','Wick'
];
const featured = ['Dundee', 'Edinburgh', 'Glasgow', 'Aberdeen'];
const get = id => document.getElementById(id);
const city = get('city');
const day = get('day');
const notice = get('notice');
const result = get('result');
const submit = document.querySelector('#search .primary');
const money = new Intl.NumberFormat('en-GB', {style: 'currency', currency: 'GBP'});
const readable = new Intl.DateTimeFormat('en-GB', {dateStyle: 'long', timeZone: 'UTC'});
const ukClock = new Intl.DateTimeFormat('en-GB', {
  year: 'numeric', month: '2-digit', day: '2-digit', timeZone: 'Europe/London'
});

function setDateRange() {
  const [d,m,y] = ukClock.format(new Date()).split('/');
  day.min = [y,m,d].join('-');
  const last = new Date(day.min);
  last.setUTCDate(last.getUTCDate() + 89);
  day.max = last.toISOString().slice(0,10);
}
setDateRange();
day.addEventListener('focus', setDateRange);
function displayDate() {
  document.querySelector('.date-value').textContent = day.value
    ? readable.format(new Date(day.value)) : 'Select a date';
}
day.addEventListener('input', displayDate);
window.addEventListener('pageshow', displayDate);
for (const name of locations) city.add(new Option(name, name));
city.value = 'Dundee';

let pending, activeQuote;
function clearSearch() {
  activeQuote = undefined;
  pending?.abort();
  pending = undefined;
  result.hidden = true;
  get('cost').hidden = true;
  get('selected-quote').hidden = true;
  get('selected-quote').textContent = '';
  notice.textContent = '';
  notice.className = '';
  submit.disabled = false;
}
city.addEventListener('change', clearSearch);
day.addEventListener('input', clearSearch);
function chooseDay() {
  get('search').scrollIntoView({block:'center'});
  day.focus({preventScroll:true});
}
get('change').addEventListener('click', chooseDay);
get('find').addEventListener('click', event => {
  event.preventDefault();
  get('search').scrollIntoView({block:'center'});
  city.focus({preventScroll:true});
});

function makeCard(name) {
  const card = document.createElement('button');
  card.className = 'card';
  card.type = 'button';
  card.setAttribute('aria-label', 'Choose ' + name);
  const img = document.createElement('img');
  img.loading = 'lazy';
  img.alt = '';
  img.addEventListener('error', () => {
    const fallback = document.createElement('span');
    fallback.className = 'missing';
    fallback.textContent = 'Map unavailable';
    img.replaceWith(fallback);
  });
  img.src = 'images/' + name.toLowerCase().replaceAll(' ', '-') + '.png';
  const label = document.createElement('span');
  label.className = 'name';
  label.textContent = name;
  card.append(img,label);
  card.addEventListener('click', () => {
    clearSearch();
    city.value = name;
    chooseDay();
  });
  return card;
}
function showCards(all) {
  const toggle = get('toggle');
  toggle.setAttribute('aria-expanded', String(all));
  toggle.querySelector('span').textContent = all ? 'Show featured locations' : 'View all 30 locations';
  get('cards').replaceChildren(...(all ? locations : featured).map(makeCard));
}
showCards(false);
get('toggle').addEventListener('click', () => showCards(get('toggle').getAttribute('aria-expanded') !== 'true'));
get('browse').addEventListener('click', () => showCards(true));

// Explain the rate and amount supplied by the Booking Service.
function explainPrice(quote) {
  const difference = Math.abs(20 - quote.forecastTemperature);
  const rate = quote.surchargePercentage;
  const amount = money.format(quote.finalPrice - quote.basePrice);
  const forecast = 'The forecast for ' + quote.location + ' is ' + quote.forecastTemperature +
    '°C, a difference of ' + difference + '°C. ';
  get('price-explanation').textContent = forecast + (rate === 0
    ? 'There is no temperature surcharge for this date.'
    : 'The ' + rate + '% surcharge adds ' + amount + ' to the ' +
      money.format(quote.basePrice) + ' room hire.');
  for (const row of document.querySelectorAll('#pricing [data-rate]')) {
    row.classList.toggle('applied', Number(row.dataset.rate) === rate);
  }
}
get('price-info').addEventListener('click', () => {
  if (!get('cost').hidden) get('pricing').showModal();
});

function showResult(name,date,quote) {
  activeQuote = quote ? Object.freeze({...quote}) : undefined;
  const dateLabel = readable.format(new Date(date));
  get('state').textContent = quote ? 'Available for the full day' : 'Already booked';
  get('state').classList.toggle('full', !quote);
  get('result-title').textContent = name + ' · ' + dateLabel;
  get('cost').hidden = !quote;
  if (quote) {
    get('summary').textContent = 'Up to ' + quote.capacity + ' delegates · Forecast ' +
      quote.forecastTemperature + '°C';
    get('base').textContent = money.format(quote.basePrice);
    get('surcharge').textContent = 'Temperature surcharge (' + quote.surchargePercentage + '%)';
    get('extra').textContent = money.format(quote.finalPrice - quote.basePrice);
    get('total').textContent = money.format(quote.finalPrice);
    explainPrice(quote);
  } else {
    get('summary').textContent = 'Choose another date or location to check availability.';
  }
  result.hidden = false;
  result.focus({preventScroll:true});
  result.scrollIntoView({block:'nearest'});
}
get('search').addEventListener('submit', async event => {
  event.preventDefault();
  clearSearch();
  setDateRange();
  if (!day.reportValidity()) return;
  const controller = new AbortController();
  pending = controller;
  const name = city.value;
  const date = day.value;
  submit.disabled = true;
  notice.textContent = 'Checking ' + name + '…';
  try {
    const quote = await checkRoom(name, date, controller.signal);
    if (pending !== controller) return;
    notice.textContent = '';
    showResult(name,date,quote);
  } catch (error) {
    if (pending !== controller) return;
    notice.className = 'error';
    notice.textContent = 'We could not confirm availability and pricing. Try again or choose another date.';
    console.warn('Room enquiry failed', error.message);
  } finally {
    if (pending === controller) {
      pending = undefined;
      submit.disabled = false;
    }
  }
});
setupAccount({
  currentQuote() {
    if (city.value !== activeQuote?.location || day.value !== activeQuote?.bookingDate) return;
    return activeQuote;
  },
  retireQuote(quote, state) {
    if (activeQuote !== quote) return;
    activeQuote = undefined;
    get('cost').hidden = true;
    if (state === 'confirmed' || state === 'unavailable') {
      get('state').textContent = 'Already booked';
      get('state').classList.toggle('full', true);
      get('summary').textContent = 'This room is reserved for the full day. Choose another date or location.';
    } else {
      result.hidden = true;
      notice.textContent = state === 'unknown'
        ? 'Check My bookings before trying again. The reservation may have been saved.'
        : 'Please check availability again to get the latest price.';
    }
  }
});
