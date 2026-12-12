const $ = selector => document.querySelector(selector);
const titles = {overview:'Главная', register:'Стать сотрудником', deliveries:'Доставки', courier:'Курьер', driver:'Водитель', operator:'Оператор', admin:'Администратор'};
let session = null;
let currentPage = 0;
let totalPages = 0;
try { session = JSON.parse(sessionStorage.getItem('deliveryflow-session') || 'null'); } catch { sessionStorage.removeItem('deliveryflow-session'); }

function showView(name) {
  document.querySelectorAll('.view').forEach(el => el.classList.toggle('active', el.id === name));
  document.querySelectorAll('.nav').forEach(el => el.classList.toggle('active', el.dataset.view === name));
  $('#page-title').textContent = titles[name];
  $('#notice').hidden = true;
  if (name === 'register') loadRegistrationHubs();
}
document.querySelectorAll('[data-view]').forEach(el => el.addEventListener('click', () => showView(el.dataset.view)));
document.querySelectorAll('[data-go]').forEach(el => el.addEventListener('click', () => showView(el.dataset.go)));

function displaySession() {
  $('#session-label').textContent = session ? `${session.role} · ${session.employeeId}` : 'Вы не вошли';
  $('#logout').hidden = !session;
  resetDriverViews();
}
function notice(message, error = false) {
  const box = $('#notice'); box.textContent = message; box.classList.toggle('error', error); box.hidden = false;
}
function showResult(selector, data) { $(selector).textContent = typeof data === 'string' ? data : JSON.stringify(data, null, 2); }
async function api(path, options = {}) {
  const {anonymous, ...requestOptions} = options;
  const headers = {...requestOptions.headers};
  if (!anonymous && session?.accessToken) headers.Authorization = `Bearer ${session.accessToken}`;
  if (requestOptions.body) headers['Content-Type'] = 'application/json';
  const response = await fetch(path, {...requestOptions, headers});
  const text = await response.text();
  let data; try { data = text ? JSON.parse(text) : null; } catch { data = text; }
  if (!response.ok) throw new Error(data?.message || `Не удалось выполнить запрос (${response.status})`);
  return data;
}
async function run(action) { try { $('#notice').hidden = true; await action(); } catch (error) { notice(error.message || 'Ошибка соединения', true); } }
function value(form, name) { return new FormData(form).get(name).trim(); }

$('#login-form').addEventListener('submit', event => { event.preventDefault(); run(async () => {
  const form = event.currentTarget;
  session = null; sessionStorage.removeItem('deliveryflow-session'); displaySession();
  const result = await api('/api/v1/auth/login', {method:'POST', body:JSON.stringify({login:value(form,'login'), password:new FormData(form).get('password')})});
  session = result; sessionStorage.setItem('deliveryflow-session', JSON.stringify(result)); form.reset(); displaySession(); notice('Вход выполнен. Выберите свой рабочий раздел.');
}); });
$('#logout').addEventListener('click', () => { session = null; sessionStorage.removeItem('deliveryflow-session'); displaySession(); notice('Вы вышли из аккаунта на этом устройстве.'); });

const registrationForm = $('#registration-form');
let registrationHubsLoaded = false;
function registrationError(message) { const el=$('#registration-error');el.textContent=message;el.hidden=false;el.scrollIntoView({block:'nearest'}); }
async function loadRegistrationHubs() {
  if(registrationHubsLoaded) return;
  const select=registrationForm.elements.hubId;
  try {
    const hubs=await api('/api/v1/hubs',{anonymous:true});
    select.replaceChildren(new Option('Выберите хаб',''));
    for(const hub of hubs) select.add(new Option(`${hub.name} · ${cities[hub.address.city] || hub.address.city}`,hub.hubId));
    registrationHubsLoaded=true;
  } catch { select.replaceChildren(new Option('Не удалось загрузить хабы',''));registrationError('Не удалось загрузить хабы. Проверьте подключение и откройте раздел снова.'); }
}
function registrationStep(number) {
  $('#registration-step-1').hidden=number!==1;$('#registration-step-2').hidden=number!==2;
  $('#step-indicator-1').classList.toggle('active',number===1);$('#step-indicator-2').classList.toggle('active',number===2);
  $('#registration-error').hidden=true;
}
function showRegistrationStatus(status) {
  const approved=status==='APPROVED';
  $('#registration-form-panel').hidden=true;$('#registration-success').hidden=false;
  $('#registration-status-label').textContent=approved?'ЗАЯВКА ОДОБРЕНА':'НА РАССМОТРЕНИИ';
  $('#registration-status-title').textContent=approved?'Вы приняты в команду!':'Заявка на рассмотрении';
  $('#registration-status-message').textContent=approved?'Администратор одобрил вашу заявку. Теперь вы можете войти по логину и паролю.':'Заявка получена. Администратор проверит вашу анкету; до принятия решения вход в аккаунт недоступен.';
  const steps=document.querySelectorAll('.status-progress .progress-item');
  steps[1].classList.toggle('done',approved);steps[1].classList.toggle('current',!approved);
  steps[2].classList.toggle('done',approved);steps[2].classList.toggle('current',false);
  steps[1].querySelector('b').textContent=approved?'✓':'2';steps[2].querySelector('b').textContent=approved?'✓':'3';
  $('#registration-success').scrollIntoView({block:'start'});
}
registrationForm.elements.role.addEventListener('change',()=>{
  const driver=registrationForm.elements.role.value==='DRIVER';$('#driver-license-field').hidden=!driver;
  registrationForm.elements.driverLicense.required=driver;registrationForm.elements.driverLicense.disabled=!driver;
});
registrationForm.elements.driverLicense.disabled=true;
$('#registration-next').addEventListener('click',async()=>{
  $('#registration-error').hidden=true;
  for(const field of $('#registration-step-1').querySelectorAll('input, select')) if(!field.disabled&&!field.reportValidity()) return;
  if(registrationForm.elements.password.value!==registrationForm.elements.passwordConfirmation.value){registrationError('Пароли не совпадают. Проверьте оба поля.');return;}
  const next=$('#registration-next');next.disabled=true;
  try {
    const role=registrationForm.elements.role.value,hub=registrationForm.elements.hubId.value;
    const offers=await api(`/api/v1/staff/employment-conditions?role=${encodeURIComponent(role)}&hubId=${encodeURIComponent(hub)}`,{anonymous:true});
    const list=$('#registration-offers');list.replaceChildren();
    if(!offers.length){registrationError('Для выбранной должности и хаба пока нет доступных условий.');return;}
    const modes={ON_SITE:'На месте',REMOTE:'Удалённо',HYBRID:'Гибрид'};
    for(const offer of offers){const label=document.createElement('label');label.className='offer-option';const radio=document.createElement('input');radio.type='radio';radio.name='offer';radio.value=offer.id;radio.required=true;const details=document.createElement('span');const title=document.createElement('strong');title.textContent=`${new Intl.NumberFormat('ru-RU').format(offer.salary)} ₽ / месяц`;const description=document.createElement('small');description.textContent=`${offer.schedule} · ${offer.startsAt.slice(0,5)}–${offer.endsAt.slice(0,5)} · ${modes[offer.workMode]||offer.workMode}`;details.append(title,description);label.append(radio,details);list.append(label);}
    registrationStep(2);$('#registration-step-2').scrollIntoView({block:'start'});
  } catch(error){registrationError(error.message||'Не удалось загрузить условия работы.');} finally {next.disabled=false;}
});
$('#registration-back').addEventListener('click',()=>registrationStep(1));
registrationForm.addEventListener('submit',async e=>{
  e.preventDefault();$('#registration-error').hidden=true;
  if(!registrationForm.reportValidity())return;
  const f=registrationForm.elements, offer=registrationForm.querySelector('input[name="offer"]:checked');
  if(!offer){registrationError('Выберите один вариант условий.');return;}
  const application={login:f.login.value.trim(),password:f.password.value,passwordConfirmation:f.passwordConfirmation.value,fullname:f.fullname.value.trim(),phone:f.phone.value.trim(),email:f.email.value.trim(),residencecountrycode:f.country.value,residenceCity:f.city.value.trim(),residenceStreet:f.street.value.trim(),residenceBuilding:f.building.value.trim(),residenceApartment:f.apartment.value.trim()||null,passportSeries:f.passportSeries.value.trim(),passportNumber:f.passportNumber.value.trim(),passportIssuedBy:f.passportIssuedBy.value.trim(),passportIssuedOn:f.passportIssuedOn.value,birdhDate:f.birthDate.value,nocriminal:f.certificate.value==='true',role:f.role.value,prefferredhubid:f.hubId.value,driverlisence:f.role.value==='DRIVER'?f.driverLicense.value==='true':null,higherEducation:f.education.value==='true',employmentconditionsId:offer.value};
  const submit=$('#registration-submit');submit.disabled=true;
  try { await api('/api/v1/staff/applications',{method:'POST',anonymous:true,body:JSON.stringify({application,acceptedConditions:f.acceptedConditions.checked})});registrationForm.reset();showRegistrationStatus('PENDING_REVIEW'); }
  catch(error){registrationError(error.message||'Не удалось отправить заявку.');} finally {submit.disabled=false;}
});
$('#application-status-form').addEventListener('submit',async e=>{
  e.preventDefault();const form=e.currentTarget,login=value(form,'login'),password=new FormData(form).get('password');
  try {const result=await api('/api/v1/staff/application-status',{method:'POST',anonymous:true,body:JSON.stringify({login,password})});form.reset();showRegistrationStatus(result.status);}
  catch {form.elements.password.value='';notice('Не удалось проверить статус. Проверьте логин и пароль. После отказа анкета удаляется.',true);}
});

$('#delivery-lookup').addEventListener('submit', e => { e.preventDefault(); run(async () => showResult('#delivery-result', await api(`/api/v1/deliveries/${encodeURIComponent(value(e.currentTarget,'id'))}`))); });
$('#order-lookup').addEventListener('submit', e => { e.preventDefault(); run(async () => showResult('#delivery-result', await api(`/api/v1/orders/${encodeURIComponent(value(e.currentTarget,'id'))}/deliveries`))); });
$('#load-hubs').addEventListener('click', () => run(async () => showResult('#delivery-result', await api('/api/v1/hubs'))));
const cities = {MOSCOW:'Москва', SAMARA:'Самара', SAINT_PETERSBURG:'Санкт-Петербург', YEKATERINBURG:'Екатеринбург', KAZAN:'Казань', VLADIVOSTOK:'Владивосток'};
document.querySelectorAll('.city-select').forEach(select => Object.entries(cities).forEach(([code, name]) => select.add(new Option(name, code))));
$('#create-delivery').addEventListener('submit', e => { e.preventDefault(); run(async () => {
  const form=e.currentTarget, v=name=>value(form,name), address=prefix=>({countryCode:v(prefix+'Country'),city:v(prefix+'City'),street:v(prefix+'Street'),building:v(prefix+'Building'),apartment:v(prefix+'Apartment')||null});
  const payload={orderId:Number(v('orderId')),sellerOrderId:Number(v('sellerOrderId')),sellerId:Number(v('sellerId')),pickupContact:{name:v('pickupName'),phone:v('pickupPhone')},pickupAddress:address('pickup'),recipient:{name:v('recipientName'),phone:v('recipientPhone')},deliveryAddress:address('delivery')};
  showResult('#delivery-result', await api('/api/v1/deliveries',{method:'POST',body:JSON.stringify(payload)})); notice('Запрос обработан.');
}); });

function button(text, action, style = 'outline') { const el=document.createElement('button'); el.className=`button ${style}`; el.textContent=text; el.addEventListener('click',action); return el; }
function courierCards(items, available) {
  const list=$('#courier-list'); list.replaceChildren();
  if (!items.length) { const empty=document.createElement('div'); empty.className='empty'; empty.textContent='Доставок пока нет.'; list.append(empty); return; }
  for (const item of items) {
    const card=document.createElement('article'); card.className='delivery-card';
    const info=document.createElement('div'); const title=document.createElement('strong');
    title.textContent=available ? `Доставка · ${item.city}` : `Доставка · ${item.status}`;
    const id=document.createElement('small'); id.textContent=`ID: ${item.deliveryId}`; info.append(title,id);
    const actions=document.createElement('div'); actions.className='delivery-actions';
    if (available) actions.append(button('Взять',()=>courierAction(item.deliveryId,'claim'),'primary'));
    else {
      actions.append(button('Открыть',()=>run(async()=>showResult('#courier-result',await api(`/api/v1/courier/deliveries/${encodeURIComponent(item.deliveryId)}`)))));
      if(item.status==='COURIER_ASSIGNED') actions.append(button('Начать',()=>courierAction(item.deliveryId,'start'),'primary'));
      if(item.status==='OUT_FOR_DELIVERY') actions.append(button('Вручено',()=>courierAction(item.deliveryId,'complete'),'primary'));
    }
    card.append(info,actions); list.append(card);
  }
}
function courierAction(id, action) { run(async()=>{ if (action==='complete' && !confirm('Подтвердить фактическое вручение получателю?')) return; const result=await api(`/api/v1/courier/deliveries/${encodeURIComponent(id)}/${action}`,{method:'POST'}); showResult('#courier-result',result); notice('Действие выполнено.'); await loadMine(); }); }
async function loadAvailable(page=0) { const result=await api(`/api/v1/courier/deliveries/available?page=${page}&size=10`); currentPage=result.page; totalPages=result.totalPages; courierCards(result.items,true); $('#pagination').hidden=false; $('#page-info').textContent=`Страница ${result.totalPages ? result.page+1 : 0} из ${result.totalPages} · всего ${result.totalItems}`; $('#previous').disabled=page===0; $('#next').disabled=page+1>=totalPages; }
async function loadMine() { courierCards(await api('/api/v1/courier/deliveries/mine'),false); $('#pagination').hidden=true; }
$('#load-available').addEventListener('click',()=>run(()=>loadAvailable()));
$('#load-mine').addEventListener('click',()=>run(loadMine));
$('#courier-detail').addEventListener('submit',e=>{e.preventDefault();run(async()=>showResult('#courier-result',await api(`/api/v1/courier/deliveries/${encodeURIComponent(value(e.currentTarget,'id'))}`)));});
$('#previous').addEventListener('click',()=>run(()=>loadAvailable(currentPage-1)));
$('#next').addEventListener('click',()=>run(()=>loadAvailable(currentPage+1)));

function resetDriverViews() {
  const driver=$('#driver-list'), handover=$('#operator-handover-list');
  driver.replaceChildren(); handover.replaceChildren();
  const driverEmpty=document.createElement('div');driverEmpty.className='empty';driverEmpty.textContent='Выберите список заданий.';driver.append(driverEmpty);
  const handoverEmpty=document.createElement('div');handoverEmpty.className='empty';handoverEmpty.textContent='Выберите список передач.';handover.append(handoverEmpty);
  $('#driver-pagination').hidden=true;$('#driver-details').hidden=true;
}
const driverStageNames = {
  DRIVER_ASSIGNED:'Задание взято — заберите товар в главном хабе',
  PICKUP_REPORTED:'Ожидается подтверждение выдачи оператором',
  IN_TRANSIT:'В пути к хабу назначения',
  ARRIVAL_REPORTED:'Ожидается приём товара оператором',
  RECEIVED_AT_DESTINATION:'Товар принят в хабе назначения'
};
let driverPage=0, driverPages=0;
function taskCity(item) { return cities[item.destinationCity] || item.destinationCity || 'Город не указан'; }
function taskCard(item, description) {
  const card=document.createElement('article');card.className='delivery-card';
  const info=document.createElement('div'),title=document.createElement('strong'),state=document.createElement('small'),id=document.createElement('small');
  title.textContent='Доставка в город ' + taskCity(item);state.textContent=description;id.textContent='ID доставки: ' + item.deliveryId;
  info.append(title,state,id);card.append(info);return card;
}
function showDriverDetails(item) {
  const box=$('#driver-details');box.replaceChildren();box.hidden=false;
  const title=document.createElement('h3');title.textContent='Сведения о задании';box.append(title);
  const details=[['Город назначения',taskCity(item)],['Этап',driverStageNames[item.stage] || item.stage],['ID доставки',item.deliveryId],['ID хаба отправления',item.originHubId],['ID хаба назначения',item.destinationHubId]];
  for(const [name,value] of details){const row=document.createElement('p');row.textContent=name+': '+value;box.append(row);}
}
function renderDriver(items, available) {
  const list=$('#driver-list');list.replaceChildren();$('#driver-details').hidden=true;
  if(!items.length){const empty=document.createElement('div');empty.className='empty';empty.textContent=available?'Доступных заданий пока нет.':'У вас пока нет активных заданий.';list.append(empty);return;}
  for(const item of items){
    const card=taskCard(item,available?'Ожидает водителя':(driverStageNames[item.stage] || item.stage));
    const actions=document.createElement('div');actions.className='delivery-actions';
    if(available) actions.append(button('Взять задание',()=>driverAction(item.deliveryId,'claim'),'primary'));
    else {
      actions.append(button('Подробнее',()=>showDriverDetails(item)));
      if(item.stage==='DRIVER_ASSIGNED') actions.append(button('Забрал товар',()=>driverAction(item.deliveryId,'pickup'),'primary'));
      if(item.stage==='IN_TRANSIT') actions.append(button('Прибыл в хаб',()=>driverAction(item.deliveryId,'arrive'),'primary'));
    }
    card.append(actions);list.append(card);
  }
}
async function loadDriverAvailable(page=0){
  const result=await api('/api/v1/driver/deliveries/available?page='+page+'&size=10');
  driverPage=result.page;driverPages=result.totalPages;renderDriver(result.items,true);$('#driver-pagination').hidden=false;
  $('#driver-page-info').textContent='Страница '+(driverPages?driverPage+1:0)+' из '+driverPages+' · всего '+result.totalItems;
  $('#driver-previous').disabled=driverPage===0;$('#driver-next').disabled=driverPage+1>=driverPages;
}
async function loadDriverMine(){const items=await api('/api/v1/driver/deliveries/mine');renderDriver(items,false);$('#driver-pagination').hidden=true;}
function driverAction(id,action){run(async()=>{
  const prompts={claim:'Взять это задание?',pickup:'Подтвердить, что вы забрали товар в главном хабе?',arrive:'Подтвердить прибытие в хаб назначения?'};
  if(!confirm(prompts[action]))return;
  await api('/api/v1/driver/deliveries/'+encodeURIComponent(id)+'/'+action,{method:'POST'});
  await loadDriverMine();
  const messages={claim:'Задание закреплено за вами.',pickup:'Сообщение отправлено. Ожидайте подтверждения оператора главного хаба.',arrive:'Сообщение отправлено. Ожидайте приёма товара оператором хаба назначения.'};
  notice(messages[action]);
});}
$('#driver-load-available').addEventListener('click',()=>run(()=>loadDriverAvailable()));
$('#driver-load-mine').addEventListener('click',()=>run(loadDriverMine));
$('#driver-previous').addEventListener('click',()=>run(()=>loadDriverAvailable(driverPage-1)));
$('#driver-next').addEventListener('click',()=>run(()=>loadDriverAvailable(driverPage+1)));

let handoverKind=null;
async function loadHandover(kind){
  const items=await api('/api/v1/operator/driver-deliveries/'+kind);handoverKind=kind;
  const list=$('#operator-handover-list');list.replaceChildren();
  if(!items.length){const empty=document.createElement('div');empty.className='empty';empty.textContent=kind==='pickups'?'Нет передач, ожидающих выдачи.':'Нет поступлений, ожидающих приёма.';list.append(empty);return;}
  for(const item of items){
    const card=taskCard(item,kind==='pickups'?'Водитель сообщил, что забрал товар':'Водитель сообщил о прибытии в хаб');
    const info=card.firstElementChild,driver=document.createElement('small');driver.textContent='ID водителя: '+item.driverId;info.append(driver);
    const action=kind==='pickups'?'confirm-pickup':'confirm-arrival';
    card.append(button(kind==='pickups'?'Подтвердить выдачу':'Подтвердить приём',()=>confirmHandover(item.deliveryId,action),'primary'));list.append(card);
  }
}
function confirmHandover(id,action){run(async()=>{
  const message=action==='confirm-pickup'?'Подтвердить, что товар передан водителю?':'Подтвердить, что товар физически принят в вашем хабе?';
  if(!confirm(message))return;
  await api('/api/v1/operator/driver-deliveries/'+encodeURIComponent(id)+'/'+action,{method:'POST'});
  await loadHandover(handoverKind);notice(action==='confirm-pickup'?'Передача водителю подтверждена.':'Приём товара подтверждён. Доставка доступна курьеру.');
});}
$('#operator-load-pickups').addEventListener('click',()=>run(()=>loadHandover('pickups')));
$('#operator-load-arrivals').addEventListener('click',()=>run(()=>loadHandover('arrivals')));

$('#operator-list').addEventListener('submit',e=>{e.preventDefault();run(async()=>showResult('#operator-result',await api(`/api/v1/operator/deliveries?status=${encodeURIComponent(value(e.currentTarget,'status'))}`)));});
$('#operator-detail').addEventListener('submit',e=>{e.preventDefault();run(async()=>showResult('#operator-result',await api(`/api/v1/operator/deliveries/${encodeURIComponent(value(e.currentTarget,'id'))}`)));});
$('#operator-update').addEventListener('submit',e=>{e.preventDefault();run(async()=>{const form=e.currentTarget;await api(`/api/v1/operator/deliveries/${encodeURIComponent(value(form,'id'))}/acceptance?status=${encodeURIComponent(value(form,'status'))}`,{method:'POST'});showResult('#operator-result','Статус изменён.');notice('Действие выполнено.');});});
async function loadApplications() {
  const items=await api('/api/v1/admin/staff-applications'); const list=$('#admin-list'); list.replaceChildren();
  if(!items.length){const empty=document.createElement('p');empty.textContent='Новых заявок пока нет.';list.append(empty);return;}
  for(const item of items){const card=document.createElement('article');card.className='delivery-card';const info=document.createElement('div');const title=document.createElement('strong');title.textContent=item.fullName;const details=document.createElement('small');details.textContent=`${item.requestedRole} · ${item.login} · ${item.applicationId}`;info.append(title,details);card.append(info,button('Рассмотреть',()=>run(async()=>{$('#admin-decision [name="id"]').value=item.applicationId;showResult('#admin-result',await api(`/api/v1/admin/staff-applications/${encodeURIComponent(item.applicationId)}`));})));list.append(card);}
}
$('#load-applications').addEventListener('click',()=>run(loadApplications));
$('#admin-decision').addEventListener('submit',e=>{e.preventDefault();run(async()=>{const id=encodeURIComponent(value(e.currentTarget,'id'));const action=e.submitter.value; if(action==='view'){showResult('#admin-result',await api(`/api/v1/admin/staff-applications/${id}`));return;}if(!confirm(action==='approve'?'Принять кандидата?':'Отказать кандидату?'))return;await api(`/api/v1/admin/staff-applications/${id}/${action}`,{method:'POST'});showResult('#admin-result','Решение сохранено.');notice('Решение сохранено.');});});
displaySession();
