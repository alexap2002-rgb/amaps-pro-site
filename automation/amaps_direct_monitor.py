#!/usr/bin/env python3
"""Read-only public buyer-site pilot. No mail, CRM, secrets or commercial admission."""
import os
from concurrent.futures import ThreadPoolExecutor
import datetime as dt
import hashlib
import io
import json
import re
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
import urllib.robotparser
import zipfile
from html.parser import HTMLParser
from pathlib import Path
from unittest import TestCase, main as unittest_main

SOURCES = (
    ("agma", "https://agma.tech/contacts/"),
    ("edaspack", "https://edaspack.ru/contacts"),
    ("ryazan-cold", "https://terem-holod.ru/kontakty/"),
    ("betar", "https://www.betar.ru/"),
    ("machunit", "https://machunit.com/services/"),
    ("ekan", "https://ekan.spb.ru/predstavitelstvo-v-rossii/"),
    ("loip", "https://loip.ru/proizvodstvo/"),
    ("econix", "https://econix.com/"),
    ("megalit", "https://www.megalit23.ru/"),
    ("labconcept", "https://labconcept.ru/about/"),
    ("pilot-011", "https://www.notis.ru/"),  # НОТИС
    ("pilot-012", "https://taurasfenix.com/oborudovanie/"),  # ТАУРАС-ФЕНИКС
    ("pilot-013", "https://topmash.ru/"),  # 1 ТОПМАШ
    ("pilot-014", "https://onitex.ru/"),  # Онитекс
    ("pilot-015", "https://www.zavodprogress.ru/"),  # Завод Прогресс
    ("pilot-016", "https://www.sayany.ru/"),  # Саяны
    ("pilot-017", "https://www.streamlux.ru/"),  # Энергетика / StreamLux
    ("pilot-018", "https://encont.ru/"),  # Эй-Си Электроникс
    ("pilot-019", "https://tess21.ru/"),  # ТЕСС-Инжиниринг
    ("pilot-020", "https://ooo-panter.ru/"),  # Пантер
    ("pilot-021", "https://eckonom.ru/"),  # ЭКО НОМ
    ("pilot-022", "https://www.liston.ru/production/"),  # Листон
    ("pilot-023", "https://laboff.ru/"),  # Лабораторные технологии
    ("pilot-024", "https://ecros.ru/"),  # Экрос
    ("pilot-025", "https://tsvet.com/"),  # ЦветХром
    ("pilot-026", "https://tagler.ru/"),  # Таглер
    ("pilot-027", "https://www.polair.com/about/"),  # Polair
    ("pilot-028", "https://nsk-oem.ru/"),  # НСК
    ("pilot-029", "https://megaholod.ru/"),  # Мегахолод
    ("pilot-030", "https://coldman.ru/"),  # COLDMAN
    ("pilot-031", "https://www.asv-holod.ru/"),  # АСВ-Холод
    ("pilot-032", "https://askholod.ru/"),  # АСК-Холод
    ("pilot-033", "https://www.rsholod.ru/o-kompanii/"),  # Росспецхолод
    ("pilot-034", "https://viya.ru/o-kompanii"),  # ВИЯ
    ("pilot-035", "https://lp.metagrup.ru/oborudovaniya-dlya-rozliva"),  # Метагрупп
    ("pilot-036", "https://proxio-tech.ru/"),  # Проксио Технологии
    ("pilot-037", "https://orelpm.ru/about"),  # Орелпищемаш
    ("pilot-038", "https://unipump.ru/company/"),  # UNIPUMP
    ("pilot-039", "https://srv.livnasos.ru/o_kompanii/informaciya_o_ao_livnynasos/"),  # Ливнынасос
    ("pilot-040", "https://www.linas-pump.ru/company/production/"),  # Линас
    ("pilot-041", "https://gkgidromash.ru/"),  # ГК Гидромаш
    ("pilot-042", "https://www.metra.ru/"),  # МЕТРА
    ("pilot-043", "https://www.uuvz.ru/ru/o-predpriyatii"),  # ЮУВЗ
    ("pilot-044", "https://phystech.ru/"),  # ФизТех
    ("pilot-045", "https://vesservice.com/"),  # Невские весы
    ("pilot-046", "https://www.tenso-m.ru/o-kompanii/"),  # Тензо-М
    ("pilot-047", "https://www.ustir.ru/o-zavode/proizvodstvo/"),  # Юстир
    ("pilot-048", "https://tenzosila.ru/"),  # Тензосила
    ("pilot-049", "https://alfaetalon.ru/production"),  # Альфа-Эталон
    ("pilot-050", "https://armantechno.kz/"),  # Arman Techno
    ("pilot-051", "https://vacuummatic.ru/"),  # Vacuummatic
    ("pilot-052", "https://stomel.ru/"),  # Стомэл-К
    ("pilot-053", "https://medtorgplus.ru/"),  # Медторг+
    ("pilot-054", "https://geosoft-dent.ru/"),  # Геософт Дент
    ("pilot-055", "https://romax.su/company"),  # Ромакс
    ("pilot-056", "https://zavodevrotank.ru/about/"),  # ЕвроТанк
    ("pilot-057", "https://milberg.ru/o-kompanii/"),  # Милберг
    ("pilot-058", "https://www.plava.ru/about/"),  # Плава
    ("pilot-059", "https://molmash-komplekt.ru/"),  # Молмаш Комплект
    ("pilot-060", "https://tdnewtech.ru/tdnt_production"),  # TDNT Engineering
    ("pilot-061", "https://molexpert.ru/"),  # Молэксперт
    ("pilot-062", "https://emkostvologda.ru/"),  # Завод молочных машин
    ("pilot-063", "https://dairymach.com/o-kompanii/"),  # Дэйримаш
    ("pilot-064", "https://semz.ru/about/"),  # СЭМЗ
    ("pilot-065", "https://shemz.ru/o-kompanii/"),  # Шебекинский машиностроительный завод
    ("pilot-066", "https://nndivo.ru/"),  # ДИВО
    ("pilot-067", "https://reno.ru/%D0%B8%D0%BD%D1%84%D0%BE%D1%80%D0%BC%D0%B0%D1%86%D0%B8%D1%8F-%D0%BE-%D0%BA%D0%BE%D0%BC%D0%BF%D0%B0%D0%BD%D0%B8%D0%B8/"),  # РИНО
    ("pilot-068", "https://spec-hlebmash.ru/"),  # СпецХлебМаш
    ("pilot-069", "https://vertro.ru/"),  # ВЕРТРО
    ("pilot-070", "https://www.ventmash.net/company/"),  # Вентмаш
    ("pilot-071", "https://ventiair.ru/"),  # VentiAir
    ("pilot-072", "https://waer-air.com/company/about/"),  # WAER
    ("pilot-073", "https://lada-flakt.ru/"),  # Лада-Флект
    ("pilot-074", "https://svs-air.com/o-kompanii/"),  # ЮгВентКом
    ("pilot-075", "https://www.hydra.ru/"),  # Гидра Фильтр
    ("pilot-076", "https://forwatec.ru/company/"),  # ФОРВАТЕК
    ("pilot-077", "https://asp-aqua.ru/"),  # АСП-АКВА
    ("pilot-078", "https://prom-water.ru/manufacture/"),  # ПромВодОчистка
    ("pilot-079", "https://ameaqua.ru/manufacture/"),  # АМЕ Аква
    ("pilot-080", "https://belproming.by/"),  # БелПромИнжиниринг
    ("pilot-081", "https://e-level.by/"),  # Элевел-системс
    ("pilot-082", "https://www.vesy.kz/o-nas"),  # Мэлком полюс
    ("pilot-083", "https://evotor.ru/about-us/production/"),  # Эвотор
    ("pilot-084", "https://www.avtomaty.ru/"),  # Автоматы.ру
    ("pilot-085", "https://www.alniko.ru/company/production/"),  # Alniko
    ("pilot-086", "https://mertech.ru/"),  # MERTECH
    ("pilot-087", "https://sushilka32b.ru/"),  # СКБ по сушилкам Брянсксельмаш
    ("pilot-088", "https://agrouspeh.ru/"),  # АгроУспех
    ("pilot-089", "https://separator31.ru/"),  # Центробежные сепараторы
    ("pilot-090", "https://xn--80akevv.xn--p1ai/page/about-us.html"),  # Замер+
    ("pilot-091", "https://vnimi.org/ob-institute"),  # ВНИМИ
    ("pilot-092", "https://niisf.ru/podrazdeleniya/vodosnabzhenie-i-vodootvedenie/laboratoriya-tekhnologicheskaya-intensifikatsiya-obektov-vodosnabzheniya-i-kanalizatsii/"),  # НИИСФ РААСН
    ("pilot-093", "https://niisantehniki.ru/testing_center"),  # НИИ сантехники
    ("pilot-094", "https://www.nioi.vniimp.ru/institute/subdivisions/laboratoriya-sistema-mashin/"),  # ВНИИ мясной промышленности — лаборатория конструирования
    ("pilot-095", "https://www.ic-bpm.ru/"),  # Биопищемаш
    ("pilot-096", "https://kb-technology.ru/company/"),  # КБ Технология
    ("pilot-097", "https://www.signal-pack.com/"),  # Сигнал-Пак
    ("pilot-098", "https://www.vectorms.ru/"),  # Вектор-МС
    ("pilot-099", "https://www.medstern.ru/oem_odm_razrabotka.html"),  # Медстерн
    ("pilot-100", "https://okb-lab.ru/"),  # ОКБ Спектромарт
    ("pilot-101", "https://owen.ru/"),
    ("pilot-102", "https://vzljot.ru/"),
    ("pilot-103", "https://meter.ru/"),
    ("pilot-104", "https://pulsarm.ru/"),
    ("pilot-105", "https://teplovodomer.ru/"),
    ("pilot-106", "https://manotom.ru/"),
    ("pilot-107", "https://akvilon.su/"),
    ("pilot-108", "https://chromatec.ru/"),
    ("pilot-109", "https://group.rostselmash.com/purchasing/bids_and_projects/tenders/"),
    ("pilot-110", "https://gomselmash.by/konkursy-zakupki/"),
    ("pilot-111", "https://ktk.evraz.com/zakupki/"),
    ("pilot-112", "https://www.phosagro.ru/procurement/competitions/"),
    ("pilot-113", "https://mmk.ru/ru/for-suppliers/supply/"),
    ("pilot-114", "https://raz.tmk-group.ru/purchases"),
    ("pilot-115", "https://www.sibur.ru/ru/procurement/buy/"),
    ("pilot-116", "https://www.sinara-group.com/company/procurement/"),
    ("pilot-117", "https://stenli.ru/o-kompanii"),
    ("pilot-118", "https://npkvip.ru/"),
    ("pilot-119", "https://ankomi.ru/about/"),
    ("pilot-120", "https://www.vtkgroup.ru/"),
    ("pilot-121", "https://emis-kip.ru/"),
    ("pilot-122", "https://decast.com/"),
    ("pilot-123", "https://stacom.ru/"),
    ("pilot-124", "https://www.gank4.ru/"),
    ("pilot-125", "https://www.optec.ru/"),
    ("pilot-126", "https://art-gas.com/"),
    ("pilot-127", "https://vital-spb.ru/"),
    ("pilot-128", "https://tomanalyt.ru/"),
    ("pilot-129", "https://www.openscience.ru/"),
    ("pilot-130", "https://zvtvestek.ru/"),
    ("pilot-131", "https://vesstroi.ru/about"),
    ("pilot-132", "https://agro-ms.ru/o-kompanii"),
    ("pilot-133", "https://smzv.ru/"),
    ("pilot-134", "https://uzvo.ru/proizvodstvo/"),
    ("pilot-135", "https://www.nartis.ru/about/"),
    ("pilot-136", "https://mirtekgroup.com/proizvodstvo"),
    ("pilot-137", "https://matritca.ru/"),
    ("pilot-138", "https://www.energomera.ru/ru/about/zavod/zip"),
    ("pilot-139", "https://miluris.ru/"),
    ("pilot-140", "https://spbzip.ru/about"),
    ("pilot-141", "https://mzep-agat.ru/about/"),
    ("pilot-142", "https://mpa-group.ru/priborostroenie"),
    ("pilot-143", "https://www.emicon.ru/"),
    ("pilot-144", "https://elesy.ru/zpsa/company/"),
    ("pilot-145", "https://atb-e.ru/otrasli/avtomatizatsiya-promyshlennogo-proizvodstva/"),
    ("pilot-146", "https://smz.su/"),
    ("pilot-147", "https://eco-systema.com/"),
    ("pilot-148", "https://engtechmash.ru/"),
    ("pilot-149", "https://bmt-i.ru/"),
    ("pilot-150", "https://www.ekodar.ru/purifayery/o-kompanii/"),
    ("pilot-151", "https://konversia.com/"),
    ("pilot-152", "https://agromash74.ru/"),
    ("pilot-153", "https://nevskiishnek.ru/nashe-proizvodstvo/"),
    ("pilot-154", "https://kirovmash.com/"),
    ("pilot-155", "https://konveyera.ru/o-kompanii/"),
    ("pilot-156", "https://holunica.ru/"),
    ("pilot-157", "https://neva-zmk.ru/product/konvejernoe-oborudovanie/"),
    ("pilot-158", "https://tehprompak.ru/"),
    ("pilot-159", "https://r-t.ru/pol_info/proizvodstvo-fasovochno-upakovochnogo-oborudovaniya/"),
    ("pilot-160", "https://mvsufa.ru/"),
    ("pilot-161", "https://aurora-pack.ru/"),
    ("pilot-162", "https://ufopack.ru/"),
    ("pilot-163", "https://www.recuper.ru/"),
    ("pilot-164", "https://www.kommash.com/"),
    ("pilot-165", "https://agropromtehnika.ru/"),
    ("pilot-166", "https://www.remsintez.com/"),
    ("pilot-167", "https://www.agristo.ru/"),
    ("pilot-168", "https://agrosplus.ru/"),
    ("pilot-169", "https://zavodagromig.ru/"),
    ("pilot-170", "https://www.smartgrain.ru/"),
    ("pilot-171", "https://rtm-zerno.ru/"),
    ("pilot-172", "https://www.agrogrant.com/"),
    ("pilot-173", "https://www.cooltech.ru/"),
    ("pilot-174", "https://tehnofrost.com/ru/"),
    ("pilot-175", "https://n-ct.ru/"),
    ("pilot-176", "https://www.belluna.ru/"),
    ("pilot-177", "https://pritochka.ru/about"),
    ("pilot-178", "https://mussonvent.ru/"),
    ("pilot-179", "https://ventagregat.ru/"),
    ("pilot-180", "https://innovent.ru/products/proizvodstvo_ventilyatorov"),
    ("pilot-181", "https://vzkam.ru/"),
    ("pilot-182", "https://www.ventprom.com/"),
    ("pilot-183", "https://mechintech.ru/"),
    ("pilot-184", "https://pressmax.ru/"),
    ("pilot-185", "https://darex.pro/"),
    ("pilot-186", "https://etaeco.ru/"),
    ("pilot-187", "https://www.millgroup.ru/shredder-industrial/"),
    ("pilot-188", "https://www.remeza.com/about/"),
    ("pilot-189", "https://kmzv.ru/"),
    ("pilot-190", "https://asozavod.ru/"),
    ("pilot-191", "https://www.chkz.ru/"),
    ("pilot-192", "https://meteor.ru/"),
    ("pilot-193", "https://www.shlz.ru/company/"),
    ("pilot-194", "https://www.liftmel.ru/about/"),
    ("pilot-195", "https://ironcrane.ru/"),
    ("pilot-196", "https://mash-invest.ru/"),
    ("pilot-197", "https://www.konner-crane.ru/"),
    ("pilot-198", "https://pzpo.ru/company/"),
    ("pilot-199", "https://vmtehnix.ru/"),
    ("pilot-200", "https://velescrane.ru/"),
    ("pilot-201", "https://zavodcranov.ru/"),
    ("pilot-202", "https://bztpa.ru/"),
    ("pilot-203", "https://eztpa.ru/"),
    ("pilot-204", "https://zavod-promarm.ru/"),
    ("pilot-205", "https://www.teplotex.ru/o-kompanii-teploteks-apv"),
    ("pilot-206", "https://etrann.com/"),
    ("pilot-207", "https://pzem.ru/"),
    ("pilot-208", "https://www.eskm-teploobmen.ru/"),
    ("pilot-209", "https://texnoseta.com/"),
    ("pilot-210", "https://ionos.ru/"),
    ("pilot-211", "https://promled.com/"),
    ("pilot-212", "https://www.planetasid.ru/"),
    ("pilot-213", "https://raduga-light.com/ru/"),
    ("pilot-214", "https://sdlux.ru/"),
    ("pilot-215", "https://alfa-kiosk.ru/about/"),
    ("pilot-216", "https://www.kiosksolutions.ru/about/"),
    ("pilot-217", "https://www.molskaz.ru/suppliers/"),
    ("pilot-218", "https://suhmk.ru/"),
    ("pilot-219", "https://vostokcement.ru/purchase/contacts/"),
    ("pilot-220", "https://asiacement.ru/tendery-i-zakupki/"),
    ("pilot-221", "https://ecz-ural.ru/etp/"),
    ("pilot-222", "https://cementum.ru/procurement/"),
    ("pilot-223", "https://tkz1965.kz/postav/"),
    ("pilot-224", "https://alfamilk.by/"),
    ("pilot-225", "https://promilk.by/"),
    ("pilot-226", "https://dozaplus.ru/"),
    ("pilot-227", "https://spectronxray.ru/"),
    ("pilot-228", "https://enspectr.ru/"),
    ("pilot-229", "https://vzornn.ru/about.html"),
    ("pilot-230", "https://cortec.ru/"),
    ("pilot-231", "https://www.okb-spectr.ru/company"),
    ("pilot-232", "https://biomer.ru/"),
    ("pilot-233", "https://christmas-plus.ru/"),
    ("pilot-234", "https://penzastek.ru/"),
    ("pilot-235", "https://microtensor.ru/"),
    ("pilot-236", "https://skymetr.ru/"),
    ("pilot-237", "https://www.gazdevice.ru/"),
    ("pilot-238", "https://www.gorgaz.ru/about/"),
    ("pilot-239", "https://www.schetpribor.ru/"),
    ("pilot-240", "https://invard.ru/"),
    ("pilot-241", "https://rivalcom.ru/blog/rivalcom_level"),
    ("pilot-242", "https://albatros.ru/catalog/signalizatory-urovnya-zhidkosti/"),
    ("pilot-243", "https://npc-manometr.ru/company/"),
    ("pilot-244", "https://www.iztech.ru/"),
    ("pilot-245", "https://www.infratest.ru/"),
    ("pilot-246", "https://www.advantix-pc.ru/"),
    ("pilot-247", "https://www.bilteh.ru/"),
    ("pilot-248", "https://nnz-ipc.ru/company/about_company_rus/about_front_man/"),
    ("pilot-249", "https://kontel.ru/"),
    ("pilot-250", "https://globalelectro.net/shkafy-avtomatiki/"),
    ("pilot-251", "https://ritm.pro/sborka-shkafov-avtomaticheskogo-upravlenija/shkafy-obshhekotelnoj-avtomatiki/"),
    ("pilot-252", "https://prizma-npp.ru/catalog/boiler-equipment/izgotovlenie-shkafov-avtomatiki-dlya-kotelnyh/"),
    ("pilot-253", "https://www.agyna.ru/catalog/426.html"),
    ("pilot-254", "https://ecrubicon.ru/company/"),
    ("pilot-255", "https://svzar.ru/about"),
    ("pilot-256", "https://nppelektronika.ru/"),
    ("pilot-257", "https://elkoms.ru/"),
    ("pilot-258", "https://www.astarta-led.ru/o-kompanii/"),
    ("pilot-259", "https://reton.com/"),
    ("pilot-260", "https://emwmed.ru/"),
    ("pilot-261", "https://kaskad-fto.ru/"),
    ("pilot-262", "https://medteco.ru/company/index.php"),
    ("pilot-263", "https://elamed.com/indexOLD.php"),
    ("pilot-264", "https://www.medscanner.ru/"),
    ("pilot-265", "https://u-sonic.ru/"),
    ("pilot-266", "https://ld.kaspz.ru/"),
    ("pilot-267", "https://analytica-lab.ru/production/"),
    ("pilot-268", "https://politenlab.ru/"),
    ("pilot-269", "https://evolight.ru/proizvoditel"),
    ("pilot-270", "https://ledart.ru/predpriyatie/"),
    ("pilot-271", "https://gcsvt.ru/"),
    ("pilot-272", "https://novaurban.ru/"),
    ("pilot-273", "https://sarosco.com/about/"),
    ("pilot-274", "https://tdsvt.ru/company/"),
    ("pilot-275", "https://helex.pro/about-us-helex/"),
    ("pilot-276", "https://promtechel.ru/"),
    ("pilot-277", "https://oxgard.ru/company/"),
    ("pilot-278", "https://www.cm-t.ru/company/about/"),
    ("pilot-279", "https://r-p-s.ru/ru/"),
    ("pilot-280", "https://infomatika.ru/products/infomats/terminal-to-pay-for-parking-stations-v-18-1/"),
    ("pilot-281", "https://massa.ru/"),
    ("pilot-282", "https://minskagroprommash.com/"),
    ("pilot-283", "https://remzavod.kz/"),
    ("pilot-284", "https://zavodastyk.kz/production/norii-transpotery-shneki/item/210"),
    ("pilot-285", "https://gzno.kz/"),
    ("pilot-286", "https://premexbel.by/"),
    ("pilot-287", "https://raskat-dst.ru/"),
    ("pilot-288", "https://polimech.ru/"),
    ("pilot-289", "https://poly-prom.ru/"),
    ("pilot-290", "https://avis-izh.ru/o-kompanii/"),
    ("pilot-291", "https://termoupak.ru/o-kompanii/"),
    ("pilot-292", "https://fkregal.ru/"),
    ("pilot-293", "https://mfzavod.com/ru/kontakty/"),
    ("pilot-294", "https://apsfood.ru/o-kompanii-apsgroup/"),
    ("pilot-295", "https://molokont.ru/"),
    ("pilot-296", "https://sicom-spb.ru/"),
    ("pilot-297", "https://ardsystems.ru/spb/page/about-page-116.html"),
    ("pilot-298", "https://dormashina.ru/"),
    ("pilot-299", "https://aeq.by/"),
    ("pilot-300", "https://zgm.kz/"),
    ("pilot-301", "https://merapribor.ru/contacts/"),
    ("pilot-302", "https://elhart.ru/contacts.html"),
    ("pilot-303", "https://sensor-automatic.ru/contacts/"),
    ("pilot-304", "https://ksspbelt.ru/kontakty/"),
    ("pilot-305", "https://telestacker.ru/kontakty"),
)
UA = "AMAPS-DirectDemandMonitor/1.0"
DETAIL_QUERY = re.compile(r"^(?:id|page|p|item|tender(?:_?id)?|order(?:_?id)?|purchase(?:_?id)?|notice(?:_?id)?|lot(?:_?id)?|news(?:_?id)?|ELEMENT_ID|section(?:_?id)?)$", re.I)
MAX_PAGES = 5
SOURCE_BUDGET = 25
MAX_DOCUMENTS = 2
MAX_DOCUMENT_BYTES = 8 * 1024 * 1024
DOCUMENT_NAME = re.compile(r"\.(?:pdf|zip|rar|docx?|xlsx?|dwg|dxf)(?:$|[?#])", re.I)
DOCUMENT_LABEL = re.compile(r"черт[её]ж|техническ\w+ задан|\bТЗ\b|спецификаци|документаци", re.I)
PROC = re.compile(r"закуп|снабжен|поставщикам|тендер|коопераци|аутсорсинг|импортозамещ|procurement|supplier|tender|zakup", re.I)
NEWS = re.compile(r"новост|news|модернизац|производств|production", re.I)
NEED = re.compile(r"требу(?:ется|ются)|ищем (?:изготовител|подрядчик|поставщик)|тендер на |разместим заказ|закупаем|приглашаем поставщиков|запрос цен|запрос котировок|запрос предложений|при[её]м предложений|предмет закупки|потребность в|закупка (?:детал|вал|втул|фланц|корпус|крыш|панел|изготовлен)", re.I)
PROFILE = re.compile(r"алюмини|Д16Т?|АМг\d*|АД31|АК12|6061", re.I)
PART = re.compile(r"корпус|крышк|панел|основани[еяй]\b|радиатор|плит[аыу]|фрезер|по (?:КД|чертеж)",re.I)
EDM = re.compile(r"электроэроз|проволочн\w* ЭДМ",re.I)
METAL = re.compile(r"\bвал(?:ы|ов|а|ик|у|ом)?\b|втул[ко]|фланц|шестер[её]н|зубчат\w+ кол[её]с|токарн|фрезер|механообработ|лазерн\w+ резк|гибк\w* (?:лист|металл)|сварн\w+ конструкц|отлив[ко]|оснастк|пресс-форм|изготовлени\w+ детал\w* по (?:КД|чертеж)",re.I)
DEADLINE = re.compile(r"(?:срок (?:подачи|при[её]ма)|окончание при[её]ма|подать до|предложения до|(?:направить|представить|подать).{0,180}?\bдо\b).{0,115}?(\d{1,2}\.\d{1,2}\.\d{4}|\d{4}-\d{2}-\d{2})", re.I)
SENSITIVE = re.compile(r"\b(?:ВПК|военн\w*|оборонн\w*|боев\w*|ракет\w*|оружи\w*|двойн\w* назначени\w*)\b", re.I)
CLOSED = re.compile(r"закупка завершена|при[её]м предложений заверш[её]н|закупка отменена|торги завершены", re.I)
OUT = Path("automation/direct-report.json")
STATE = Path("automation/direct-state.json")

def utc():
    return dt.datetime.now(dt.timezone.utc).isoformat()

def digest(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()

def origin(url):
    p = urllib.parse.urlsplit(url)
    return (p.hostname or "").removeprefix("www.")

def safe_url(base, href):
    try:
        p = urllib.parse.urlsplit(urllib.parse.urljoin(base, href))
        if p.scheme != "https" or origin(base) != origin(p.geturl()) or p.username or p.password or p.port not in (None, 443):
            return None
        if re.search(r"\.(?:pdf|zip|rar|docx?|xlsx?|dwg|dxf|jpg|png)$", p.path, re.I):
            return None
        if re.search(r"/(?:login|auth|cart|checkout|personal)(?:/|$)", p.path, re.I):
            return None
        # Preserve only bounded public navigation identifiers; discard tracking,
        # session, auth, free-text search and other arbitrary parameters.
        q = [(k, v) for k,v in urllib.parse.parse_qsl(p.query, max_num_fields=40)
             if DETAIL_QUERY.fullmatch(k) and re.fullmatch(r"[A-Za-z0-9_-]{1,80}", v)]
        return p._replace(fragment="", query=urllib.parse.urlencode(sorted(q))).geturl()
    except ValueError:
        return None

def document_url(base, href):
    """Public same-origin document links only; no tokens or login paths."""
    try:
        p = urllib.parse.urlsplit(urllib.parse.urljoin(base, href))
        if (p.scheme != "https" or origin(base) != origin(p.geturl()) or p.username or p.password
                or p.port not in (None, 443) or re.search(r"/(?:login|auth|cart|checkout|personal)(?:/|$)", p.path, re.I)):
            return None
        q = urllib.parse.parse_qsl(p.query, max_num_fields=40, keep_blank_values=True)
        if any(not (DETAIL_QUERY.fullmatch(k) or k.lower() in ("fileid","file_id","ids"))
               or not re.fullmatch(r"[A-Za-z0-9_-]{1,80}",v) for k,v in q):
            return None
        return p._replace(fragment="").geturl()
    except ValueError:
        return None

def document_links(base, page):
    found = {}
    for href, label in page.links:
        if DOCUMENT_NAME.search(href) or (DOCUMENT_LABEL.search(label) and re.search(r"download|files?/",href,re.I)):
            url = document_url(base,href)
            if url:
                found[url] = int(bool(DOCUMENT_LABEL.search(label)))
    return sorted(found,key=lambda u:(-found[u],u))

def inspect_document(data, content_type):
    """Validate bytes, not a clickable link or HTTP 200; never extract to disk."""
    if not data or len(data)>MAX_DOCUMENT_BYTES:
        raise ValueError("файл пуст или превышает лимит")
    if "html" in content_type.lower() or data.lstrip().startswith(b"<"):
        raise ValueError("вместо документа получен HTML")
    result = {"bytes":len(data),"sha256":hashlib.sha256(data).hexdigest()}
    if data.startswith(b"PK\x03\x04"):
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            entries=archive.infolist()
            if not entries or len(entries)>500 or sum(e.file_size for e in entries)>64*1024*1024:
                raise ValueError("небезопасный объём архива")
            if any(e.flag_bits & 1 or e.filename.startswith(('/', '\\')) or '..' in e.filename.replace('\\','/').split('/') or re.match(r'^[A-Za-z]:',e.filename) or (e.external_attr>>16)&0o170000==0o120000 for e in entries):
                raise ValueError("небезопасная запись или шифрование архива")
            if archive.testzip() is not None:
                raise ValueError("ошибка CRC архива")
            result.update(format="ZIP",members=len(entries))
    elif data.startswith(b"%PDF-") and b"%%EOF" in data[-2048:]:
        result.update(format="PDF")
    else:
        raise ValueError("формат документа не подтверждён")
    return result

def check_documents(base,page,fetch_document):
    links=document_links(base,page)
    checks=[]
    for url in links[:MAX_DOCUMENTS]:
        row={"route_sha256":digest(url),"checked_utc":utc()}
        try:
            data,typ=fetch_document(url)
            row.update(inspect_document(data,typ),status="файл получен, содержание ТЗ не квалифицировано")
        except urllib.error.HTTPError as ex:
            row.update(status="не получен",error="HTTP "+str(ex.code))
            checks.append(row)
            if ex.code in (401,403,429):
                break
            continue
        except (OSError,ValueError,zipfile.BadZipFile,RuntimeError,NotImplementedError) as ex:
            # Never include URL, file name, document data or arbitrary exception text in public logs.
            safe_errors=("файл пуст или превышает лимит","вместо документа получен HTML","небезопасный объём архива","небезопасная запись или шифрование архива","ошибка CRC архива","формат документа не подтверждён","robots.txt: доступ запрещён правилами","robots.txt: правила недоступны","robots.txt: правила не подтверждены","перенаправление документа запрещено","лимит перенаправлений документа","истёк лимит времени источника","страница превышает лимит")
            row.update(status="не получен",error=str(ex) if str(ex) in safe_errors else type(ex).__name__)
        checks.append(row)
    return len(links),checks

class Page(HTMLParser):
    def __init__(self):
        super().__init__(convert_charrefs=True)
        self.skip = 0
        self.text = []
        self.links = []
        self.link = None
    def handle_starttag(self, tag, attrs):
        if tag in ("script", "style", "noscript", "footer"):
            self.skip += 1
        if self.skip == 0 and tag == "a":
            self.link = [dict(attrs).get("href", ""), ""]
    def handle_data(self, data):
        if not self.skip:
            self.text.append(data)
            if self.link is not None:
                self.link[1] += " " + data
    def handle_endtag(self, tag):
        if tag in ("script", "style", "noscript", "footer"):
            self.skip = max(0, self.skip - 1)
        if tag == "a" and self.link is not None:
            self.links.append(self.link)
            self.link = None
    def normalized(self):
        return " ".join(" ".join(self.text).split())

def route_links(base, page, procurement_context=False):
    found = {}
    for href, label in page.links:
        url = safe_url(base, href)
        if not url or url.rstrip("/") == base.rstrip("/"):
            continue
        key = label + " " + urllib.parse.urlsplit(url).path
        # A procurement listing may link to detail pages by number/title
        # rather than repeat "закупка" in every anchor.
        if (METAL.search(key) or EDM.search(key) or (PROFILE.search(key) and PART.search(key))) and (PROC.search(key) or NEED.search(key) or procurement_context):
            found[url] = 5
        elif PROC.search(key):
            found[url] = 4
        elif procurement_context and (re.search(r"\b\d{4,}\b|подробн|извещени|документаци|техническ\w+ задан",key,re.I) or urllib.parse.urlsplit(url).query):
            found[url] = 3
        elif NEWS.search(key):
            found.setdefault(url, 1)
    return sorted(found, key=lambda x: (-found[x], x))

def stream(text):
    if SENSITIVE.search(text) or CLOSED.search(text):
        return None
    secondary=False
    for m in NEED.finditer(text):
        if re.match(r"приглашаем поставщиков[^.!?]{0,100}провести[^.!?]{0,70}испытани|требу(?:ется|ются)\s+(?:токар|фрезеровщик|оператор|сотрудник|инженер|сварщик)",text[m.start():m.start()+230],re.I):
            continue
        area=text[max(0,m.start()-90):m.end()+180]
        if EDM.search(area) or (PROFILE.search(area) and PART.search(area)):
            return "А"
        if METAL.search(area):
            secondary=True
    return "Б" if secondary else None

def totals(sources):
    return {k:len({c["content_sha256"] for s in sources for c in s["checks"]
                   if c.get("stream")==k}) for k in ("А","Б")}

def candidate_source_ids(sources):
    return {k:[s["source"] for s in sources if any(c.get("stream")==k for c in s["checks"])]
            for k in ("А","Б")}

def deadline_dates(text):
    dates = []
    for m in DEADLINE.finditer(text):
        raw = m.group(1)
        for fmt in ("%d.%m.%Y", "%Y-%m-%d"):
            try:
                dates.append(dt.datetime.strptime(raw,fmt).date())
                break
            except ValueError:
                pass
    return dates

def classify(text):
    if SENSITIVE.search(text):
        return "исключено: назначение требует проверки"
    if CLOSED.search(text):
        return "исключено: закрытая процедура"
    demand=stream(text)
    dates=deadline_dates(text)
    # List pages often retain expired notices. Date alone is not proof of
    # a current order; if every explicit response deadline is past, exclude.
    if demand and dates and all(d < dt.datetime.now(dt.timezone.utc).date() for d in dates):
        return "исключено: явно истёк срок приёма предложений"
    if demand and dates:
        return "сигнал: требуется проверка срока, ТЗ, покупателя и гражданского назначения"
    if demand:
        return "сигнал: требуется подтвердить свободный спрос и срок"
    return "нет доказанного сигнала в прочитанном тексте"

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None

class Fetcher:
    def __init__(self):
        self.robots = {}
        self.robot_reasons = {}
        self.deadline = time.monotonic() + SOURCE_BUDGET
        self.opener = urllib.request.build_opener(NoRedirect())
    def raw(self, url, max_bytes=1500000, accept="text/html,text/plain"):
        req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept": accept})
        remaining = self.deadline - time.monotonic()
        if remaining <= 0:
            raise TimeoutError("истёк лимит времени источника")
        with self.opener.open(req, timeout=min(6, remaining)) as rsp:
            b = rsp.read(max_bytes + 1)
            if len(b) > max_bytes:
                raise ValueError("страница превышает лимит")
            return b, rsp.headers.get("Content-Type","")
    def allowed(self, url):
        p = urllib.parse.urlsplit(url)
        host = p.scheme + "://" + p.netloc
        if host not in self.robots:
            rp = urllib.robotparser.RobotFileParser()
            try:
                # A canonical HTTPS www/non-www redirect of robots.txt is
                # normal. Follow it only on the same origin family and only
                # to robots.txt; never bypass a deny, 403, 429 or unknown policy.
                target = host + "/robots.txt"
                seen = {target}
                for _ in range(3):
                    try:
                        b, typ = self.raw(target, 512000)
                        if "html" in typ or b.lstrip().startswith(b"<"):
                            raise ValueError("robots.txt: вместо правил получен HTML")
                        rp.parse(b.decode("utf-8-sig").splitlines())
                        break
                    except urllib.error.HTTPError as ex:
                        if ex.code == 404:
                            rp.parse([])
                            break
                        if ex.code not in (301,302,303,307,308):
                            raise
                        dest = safe_url(target, ex.headers.get("Location",""))
                        if not dest or dest in seen or urllib.parse.urlsplit(dest).path != "/robots.txt" or urllib.parse.urlsplit(dest).query:
                            raise ValueError("robots.txt: запрещённое перенаправление")
                        seen.add(dest)
                        target = dest
                else:
                    raise ValueError("robots.txt: предел перенаправлений")
            except urllib.error.HTTPError as ex:
                self.robots[host] = None
                self.robot_reasons[host] = "robots.txt: HTTP " + str(ex.code)
                return False
            except (OSError, ValueError, UnicodeError) as ex:
                self.robots[host] = None
                self.robot_reasons[host] = "robots.txt: правила недоступны" if isinstance(ex,OSError) else "robots.txt: правила не подтверждены"
                return False
            self.robots[host] = rp
        rp = self.robots[host]
        if rp is None:
            return False
        allowed = rp.can_fetch(UA, url)
        if not allowed:
            self.robot_reasons[host] = "robots.txt: доступ запрещён правилами"
        return allowed

    def get(self, url):
        if not self.allowed(url):
            p = urllib.parse.urlsplit(url)
            raise ValueError(self.robot_reasons.get(p.scheme + "://" + p.netloc,"robots.txt: правила не подтверждены"))
        target = url
        seen = {url}
        for _ in range(3):
            try:
                b, typ = self.raw(target, 4000000 if origin(target) == "evotor.ru" else 1500000)
                break
            except urllib.error.HTTPError as ex:
                if ex.code not in (301,302,303,307,308):
                    raise
                dest = safe_url(target, ex.headers.get("Location",""))
                if not dest or dest in seen or not self.allowed(dest):
                    raise ValueError("перенаправление не разрешено")
                seen.add(dest)
                target = dest
        else:
            raise ValueError("лимит перенаправлений")
        if "html" not in typ:
            raise ValueError("не HTML")
        enc = re.search(r"charset=[\"']?([\w-]+)", typ, re.I)
        if not enc:
            enc = re.search(rb"charset\s*=\s*[\"']?([\w-]+)", b[:4096], re.I)
            encoding = enc.group(1).decode("ascii") if enc else "utf-8-sig"
        else:
            encoding = enc.group(1)
        return b.decode(encoding, errors="replace"), target

    def get_document(self,url):
        target=url
        seen={url}
        for _ in range(3):
            if not self.allowed(target):
                p=urllib.parse.urlsplit(target)
                raise ValueError(self.robot_reasons.get(p.scheme+"://"+p.netloc,"robots.txt: правила не подтверждены"))
            try:
                return self.raw(target,MAX_DOCUMENT_BYTES,"application/zip,application/pdf,application/octet-stream,*/*;q=0.1")
            except urllib.error.HTTPError as ex:
                if ex.code not in (301,302,303,307,308):
                    raise
                dest=document_url(target,ex.headers.get("Location",""))
                if not dest or dest in seen:
                    raise ValueError("перенаправление документа запрещено")
                seen.add(dest)
                target=dest
        raise ValueError("лимит перенаправлений документа")

def check_source(key, seed, fetch, previous, current, fetch_document=None):
    out = {"source":key,"seed":seed,"attempt_utc":utc(),"checks":[],"fallback_required":True,
           "confirmed_orders":0,"new_signals":None,"coverage":"Н/Д"}
    queue = [seed]
    root = urllib.parse.urlunsplit(urllib.parse.urlsplit(seed)._replace(path="/",query="",fragment=""))
    signal_count, changed, successes = 0, 0, 0
    visited = set()
    deadline = time.monotonic() + SOURCE_BUDGET
    while queue and len(visited)<MAX_PAGES and time.monotonic()<deadline:
        url = queue.pop(0)
        if url in visited:
            continue
        visited.add(url)
        row = {"kind":"исходная страница" if url==seed else "официальный раздел","checked_utc":utc()}
        # Public repository: no deal URL, text, contact, documents, or private data in artifacts.
        route_id = digest(url)
        row["route_sha256"] = route_id
        prior = previous.get(route_id, {})
        # Keep only hashes and timestamps. Failed pages also rotate, so one
        # broken branch cannot monopolize the bounded page budget.
        current[route_id] = dict(prior, last_attempt_utc=row["checked_utc"])
        try:
            fetched = fetch(url)
            h, effective = fetched if isinstance(fetched, tuple) else (fetched, url)
            if effective != url:
                visited.add(effective)
            page = Page()
            page.feed(h)
            text = page.normalized()
            if len(text)<120 or text.count("\ufffd")>10 or re.search(r"captcha|access denied|проверка браузера",text[:250],re.I):
                raise ValueError("содержание не распознано")
            sha = digest(text)
            first = prior.get("first_seen_utc", row["checked_utc"])
            changed_now = bool(prior.get("sha256")) and prior["sha256"] != sha
            decision = classify(text)
            row["stream"] = stream(text) if decision.startswith("сигнал:") else None
            current[route_id] = {"sha256":sha,"first_seen_utc":first,"last_success_utc":row["checked_utc"],"last_attempt_utc":row["checked_utc"]}
            row.update(status="прочитано",content_sha256=sha,first_seen_utc=first,changed=changed_now,decision=decision)
            successes += 1
            if decision.startswith("сигнал:"):
                signal_count += 1
                changed += int(not prior.get("sha256") or changed_now)
            # Keep document discovery separate from verified reading or demand.
            row["linked_documents"]=len(document_links(effective,page))
            if decision.startswith("сигнал:"):
                row["qualification_status"]="НЕ ЗАВЕРШЕНА"
                row["commercial_admission"]=False
                if fetch_document is not None:
                    _,row["document_checks"]=check_documents(effective,page,fetch_document)
                    row["documents_pending"]=max(0,row["linked_documents"]-sum("sha256" in d for d in row["document_checks"]))
                else:
                    row["document_checks"]=[]
                    row["documents_pending"]=row["linked_documents"]
            # Follow bounded procurement links from listing to detail;
            # relative links must resolve against the final canonical URL.
            context = bool(PROC.search(urllib.parse.urlsplit(effective).path))
            row["procurement_route"] = context
            links = route_links(effective,page,context)
            # Re-discover links rather than storing raw procurement URLs.
            # Unvisited/oldest attempts win; current link rank breaks ties.
            # Do not truncate links before rotation, or later links starve forever.
            queue = list(dict.fromkeys(l for l in links + queue if l not in visited))
            if url == seed and root not in visited and root not in queue:
                queue.append(root)
            queue.sort(key=lambda l: previous.get(digest(l), {}).get("last_attempt_utc",
                                    previous.get(digest(l), {}).get("last_success_utc", "")))
        except urllib.error.HTTPError as ex:
            row.update(status="Н/Д",error="HTTP "+str(ex.code))
            if ex.code in (403,429):
                out["access_limited"]=True
                queue.clear()
            elif ex.code in (404,410) and url == seed and root not in visited:
                queue.append(root)
        except (OSError,ValueError,LookupError) as ex:
            row.update(status="Н/Д",error=str(ex)[:100])
        except Exception as ex:
            row.update(status="Н/Д",error=type(ex).__name__)
            queue.clear()
        out["checks"].append(row)
    out.update(pages_read=successes,observed_signals=signal_count if successes else None,
               new_or_changed_observed_signals=changed if successes else None,
               budget_exhausted=bool(queue),
               status="прочитано — ограниченная выборка" if successes else "Н/Д — требуется адресный резерв")
    return out

def write(path, obj):
    path.parent.mkdir(parents=True,exist_ok=True)
    tmp=path.with_suffix(".tmp")
    tmp.write_text(json.dumps(obj,ensure_ascii=False,indent=2),encoding="utf-8")
    tmp.replace(path)

CORE = 10

def selected_sources(hour):
    return SOURCES[:CORE] + SOURCES[CORE + hour % 2::2]

def plan(meta, slot, scheduled):
    last, group = meta.get("slot"), meta.get("group")
    if type(last) is not int or group not in (0, 1):
        return SOURCES, 0, "cold"
    if meta.get("registry_size",100) != len(SOURCES):
        return SOURCES, 1-group, "registry_change"
    if scheduled and slot == last:
        return (), group, "already_scanned"
    if slot != last + 1 or not scheduled:
        return SOURCES, 1-group, "recovery" if scheduled else "forced"
    # Failed domains from the preceding cycle must not wait a full rotation.
    # No same-cycle repeat of an unsuccessful direct request.
    failed = set(meta.get("failed_sources", []))
    regular = selected_sources(1-group)
    retry = tuple(item for item in SOURCES if item[0] in failed and item not in regular)
    return regular + retry, 1-group, "rotation_recovery" if retry else "rotation"

def run():
    try:
        prev=json.loads(STATE.read_text(encoding="utf-8"))
        if not isinstance(prev,dict):
            prev={}
        prev={k:v for k,v in prev.items() if isinstance(v,dict)}
    except (OSError,ValueError):
        prev={}
    current=dict(prev)
    now=dt.datetime.now(dt.timezone.utc)
    slot=int(now.timestamp()//3600)
    selected,group,mode=plan(prev.get("_scan",{}),slot,os.getenv("GITHUB_EVENT_NAME") == "schedule")
    if not selected:
        print("AMAPS_SKIP_V1",mode,slot)
        return 0
    def worker(item):
        key,url=item
        local={}
        fetcher=Fetcher()
        report=check_source(key,url,fetcher.get,prev,local,fetcher.get_document)
        return report,local
    sources=[]
    with ThreadPoolExecutor(max_workers=10) as pool:
        for report,local in pool.map(worker,selected):
            sources.append(report)
            current.update(local)
    successes=sum(bool(s["pages_read"]) for s in sources)
    failed = [s["source"] for s in sources if not s["pages_read"]]
    report={"schema":"AMAPS_DIRECT_V1","time_utc":utc(),"configured_sources":len(SOURCES),
        "scheduled_sources":len(selected),"unselected_sources":len(SOURCES)-len(selected),"rotation_group":group,"scan_mode":mode,"slot_utc":slot,
        "sources_read":successes,"sources_unread":len(failed),"unread_source_ids":failed,
        "pages_read":sum(s["pages_read"] for s in sources),
        "sources_with_budget_exhausted":sum(bool(s["budget_exhausted"]) for s in sources),
        "budget_exhausted_source_ids":[s["source"] for s in sources if s["budget_exhausted"]],
        "procurement_pages_read":sum(c.get("procurement_route",False) for s in sources for c in s["checks"]),
        "candidate_pages_by_stream":totals(sources),"candidate_source_ids_by_stream":candidate_source_ids(sources),"coverage_complete":False,"confirmed_qualified_orders":0,"new_confirmed_orders":None,
        "qualification_complete":False,
        "documents_attempted":sum(len(c.get("document_checks",[])) for s in sources for c in s["checks"]),
        "documents_received":sum("sha256" in d for s in sources for c in s["checks"] for d in c.get("document_checks",[])),
        "documents_pending":sum(c.get("documents_pending",0) for s in sources for c in s["checks"]),
        "commercial_admission":False,"sources":sources,
        "status":"Н/Д — ни один источник не прочитан" if successes==0 else "ограниченная выборка — требуется проверка первоисточника и адресный резерв"}
    write(OUT,report)
    if successes:
        current["_scan"]={"slot":slot,"group":group,"registry_size":len(SOURCES),
                          "failed_sources":failed}
        write(STATE,current)
    print("AMAPS_DIRECT_V1 "+json.dumps({k:v for k,v in report.items() if k!="sources"},ensure_ascii=False),flush=True)
    for s in sources:
        print(s["source"],s["status"],"страниц:",s["pages_read"],"сигналов:",s["observed_signals"],"резерв: обязателен",flush=True)
    return 2 if not successes else 0

class Tests(TestCase):
    def test_document_link_priority_and_safety(self):
        p=Page(); p.feed('<a href="/drawing.zip">Чертежи</a><a href="/app/files/download/abc">Техническое задание</a><a href="/form.pdf">Форма</a><a href="https://elsewhere.test/secret.zip">ТЗ</a><a href="/file.zip?token=hidden">ТЗ</a>')
        self.assertEqual(document_links("https://example.org/",p),["https://example.org/app/files/download/abc","https://example.org/drawing.zip","https://example.org/form.pdf"])

    def test_zip_bytes_not_html(self):
        b=io.BytesIO()
        with zipfile.ZipFile(b,"w") as z: z.writestr("drawing.txt","test")
        self.assertEqual(inspect_document(b.getvalue(),"application/zip")["members"],1)
        with self.assertRaisesRegex(ValueError,"HTML"):
            inspect_document(b"<html>Bidzaar</html>","text/html")
        with self.assertRaisesRegex(ValueError,"формат"):
            inspect_document(b"not a document","application/zip")

    def test_archive_unsafe_path(self):
        b=io.BytesIO()
        with zipfile.ZipFile(b,"w") as z: z.writestr("../outside.txt","test")
        with self.assertRaisesRegex(ValueError,"небезопасная запись"):
            inspect_document(b.getvalue(),"application/zip")

    def test_document_robots_denial(self):
        f=Fetcher(); seen=[]
        def raw(url,max_bytes=1500000,accept="text/html,text/plain"):
            seen.append(url)
            if url.endswith("/robots.txt"):
                return b"User-agent: *\nDisallow: /api/filestorage/files/download\n", "text/plain"
            raise AssertionError("must not request blocked route")
        f.raw=raw
        with self.assertRaisesRegex(ValueError,"доступ запрещён"):
            f.get_document("https://example.org/api/filestorage/files/download?ids=abc")
        self.assertEqual(seen,["https://example.org/robots.txt"])

    def test_candidate_archive_evidence_and_no_admission(self):
        base="https://example.org/"
        b=io.BytesIO()
        with zipfile.ZipFile(b,"w") as z: z.writestr("private_drawing.txt","private text")
        page='<p>'+('Требуется изготовление валов по чертежам. Приём предложений до 31.12.2099. '*4)+'</p><a href="/drawings.zip">Чертежи</a>'
        r=check_source("test",base,lambda _:page,{}, {},lambda _:(b.getvalue(),"application/zip"))
        c=r["checks"][0]
        self.assertEqual(c["qualification_status"],"НЕ ЗАВЕРШЕНА")
        self.assertFalse(c["commercial_admission"])
        self.assertEqual(c["document_checks"][0]["members"],1)
        self.assertNotIn("private_drawing",str(r))
        self.assertNotIn("private text",str(r))
        self.assertNotIn("https://example.org/drawings.zip",str(r))

    def test_document_html_does_not_count_as_received(self):
        p=Page(); p.feed('<a href="/drawing.zip">Чертежи</a>')
        _,rows=check_documents("https://example.org/",p,lambda _: (b"<html>Bidzaar</html>","text/html"))
        self.assertEqual(rows[0]["error"],"вместо документа получен HTML")
        self.assertNotIn("sha256",rows[0])

    def test_rotation(self):
        a,b=map(set,(selected_sources(0),selected_sources(1)))
        self.assertGreaterEqual(len(SOURCES),300)
        self.assertEqual(len({key for key, url in SOURCES}), len(SOURCES))
        self.assertTrue(all(safe_url(url, url) == url for key, url in SOURCES))
        self.assertEqual(len({origin(url) for key,url in SOURCES}),len(SOURCES))
        self.assertEqual(len(a),CORE + (len(SOURCES)-CORE+1)//2)
        self.assertEqual(len(b),CORE + (len(SOURCES)-CORE)//2)
        self.assertEqual(a|b,set(SOURCES))
        self.assertEqual(a&b,set(SOURCES[:CORE]))

    def test_domain_and_file(self):
        base="https://example.org/"
        self.assertIsNone(safe_url(base,"https://other.example/zakupki"))
        self.assertIsNone(safe_url(base,"/order.pdf"))
        self.assertIsNone(safe_url(base,"http://example.org/zakupki"))
        self.assertEqual(safe_url(base,"/zakupki?tracking=1#x"),"https://example.org/zakupki")
    def test_rank(self):
        p=Page()
        p.feed('<a href="/news">Новости</a><a href="/zakupki">Закупки</a><a href="/catalog">Каталог</a>')
        self.assertEqual(route_links("https://example.org/",p)[0],"https://example.org/zakupki")
    def test_filter(self):
        self.assertTrue(classify("Требуется корпус Д16Т. Приём предложений до 31.12.2099").startswith("сигнал"))
        self.assertTrue(classify("Требуется корпус Д16Т. Оборонная продукция").startswith("исключено"))
        self.assertFalse(classify("Мы продаём алюминиевые корпуса").startswith("сигнал"))
        self.assertTrue(classify("Закупка отменена. Требуется Д16Т").startswith("исключено"))
    def test_error_not_zero(self):
        def fail(_): raise urllib.error.HTTPError("https://example.org/",429,"limited",{},None)
        r=check_source("test","https://example.org/",fail,{}, {})
        self.assertIsNone(r["new_signals"])
        self.assertTrue(r["fallback_required"])
        self.assertEqual(r["pages_read"],0)
    def test_dedup_and_no_admission(self):
        html="<p>"+("Требуется изготовление корпуса Д16Т. Приём предложений до 31.12.2099. "*4)+"</p>"
        state={}
        first=check_source("test","https://example.org/",lambda _:html,{},state)
        again=check_source("test","https://example.org/",lambda _:html,state,{})
        self.assertEqual(first["new_or_changed_observed_signals"],1)
        self.assertEqual(again["new_or_changed_observed_signals"],0)
        self.assertEqual(again["confirmed_orders"],0)
        self.assertNotIn("Д16Т",json.dumps(first,ensure_ascii=False))

    def test_supply_offer_and_context(self):
        offer="Приглашаем поставщиков и производителей вентиляции провести испытания в нашей лаборатории. Алюминий"
        self.assertFalse(classify(offer).startswith("сигнал"))
        self.assertTrue(classify(offer+" Закупаем алюминиевые корпуса").startswith("сигнал"))
        self.assertFalse(classify("Требуется сотрудник "+"каталог "*70+"алюминий").startswith("сигнал"))

    def test_gap_and_rotation(self):
        self.assertEqual(plan({"slot":6,"group":0,"registry_size":100},6,True)[2],"registry_change")
        for slot in (6,14,12):
            self.assertEqual(len(plan({},slot,True)[0]),len(SOURCES))
        meta={"slot":6,"group":0,"registry_size":len(SOURCES)}
        self.assertEqual(plan(meta,7,True)[0],selected_sources(1))
        self.assertEqual(len(plan(meta,14,True)[0]),len(SOURCES))
        self.assertEqual(len(plan(meta,6,True)[0]),0)
        self.assertEqual(len(plan(meta,6,False)[0]),len(SOURCES))
        self.assertEqual(len(plan({"slot":"bad"},7,True)[0]),len(SOURCES))

    def test_limited_section(self):
        def limited(url):
            if url.endswith("/"):
                return "x"*140+'<a href="/news">Новости</a><a href="/zakupki">Закупки</a>'
            raise urllib.error.HTTPError(url,429,"limited",{},None)
        r=check_source("test","https://example.org/",limited,{}, {})
        self.assertEqual(len(r["checks"]),2)

    def test_isolation(self):
        def broken(url):
            raise RuntimeError("private")
        r=check_source("test","https://example.org/",broken,{}, {})
        self.assertEqual(r["pages_read"],0)
        self.assertNotIn("private",str(r))

    def test_buyer_streams(self):
        for phrase, target in [
            ("Ищем подрядчика на фрезеровку корпуса Д16Т по чертежам", "А"),
            ("Требуется изготовление валов и втулок по чертежам", "Б"),
            ("Приглашаем поставщиков на лазерную резку стали", "Б"),
            ("Закупаем алюминиевые корпуса по КД", "А"),
            ("Требуется токарь для изготовления валов", None),
            ("Изготовим валы по вашим чертежам", None),
            ("Закупаем алюминиевый прокат", None),
            ("Требуется изготовление втулок. Закупка отменена", None),
            ("Закупаем валы для военной техники", None),
            ("Требуется электроэрозионная обработка", "А"),
            ("Закупка валов и втулок по чертежам", "Б"),
            ("Предмет закупки: алюминиевые корпуса по КД", "А"),
            ("Запрос котировок: изготовление оснастки", "Б")]:
            with self.subTest(phrase=phrase):
                self.assertEqual(stream(phrase),target)

    def test_robots_canonical_redirect(self):
        f=Fetcher()
        seen=[]
        def raw(url,max_bytes=1500000):
            seen.append(url)
            if url=="https://example.org/robots.txt":
                raise urllib.error.HTTPError(url,301,"redirect",{"Location":"https://www.example.org/robots.txt"},None)
            if url=="https://www.example.org/robots.txt":
                return b"User-agent: *\nDisallow: /private\n", "text/plain"
            raise AssertionError(url)
        f.raw=raw
        self.assertTrue(f.allowed("https://example.org/public"))
        self.assertFalse(f.allowed("https://example.org/private"))
        self.assertEqual(len(seen),2)
    def test_robots_forbidden_not_bypassed(self):
        f=Fetcher()
        seen=[]
        def raw(url,max_bytes=1500000):
            seen.append(url)
            raise urllib.error.HTTPError(url,403,"forbidden",{},None)
        f.raw=raw
        self.assertFalse(f.allowed("https://example.org/public"))
        self.assertEqual(seen,["https://example.org/robots.txt"])
        self.assertEqual(f.robot_reasons["https://example.org"],"robots.txt: HTTP 403")
    def test_robots_external_redirect_not_followed(self):
        f=Fetcher()
        seen=[]
        def raw(url,max_bytes=1500000):
            seen.append(url)
            raise urllib.error.HTTPError(url,302,"redirect",{"Location":"https://other.example/robots.txt"},None)
        f.raw=raw
        self.assertFalse(f.allowed("https://example.org/public"))
        self.assertEqual(len(seen),1)
    def test_expired_deadline_excluded(self):
        old = "Тендер на закупку и поставку оснастки для станков. Коммерческое предложение необходимо направить на электронную почту до 17:00 по Московскому времени 23.01.2026 г."
        self.assertIn("истёк срок",classify(old.replace("23.01.2026","23.01.2000")))
        html="<p>"+old.replace("23.01.2026","23.01.2000")+"</p>"
        r=check_source("test","https://example.org/",lambda _:html,{}, {})
        self.assertEqual(r["observed_signals"],0)
        self.assertIsNone(r["checks"][0]["stream"])
        self.assertTrue(classify(old.replace("23.01.2026","23.01.2099")).startswith("сигнал"))
    def test_nested_tender_keeps_identifier(self):
        base="https://example.org/"
        seen=[]
        pages={
            base:"<p>"+("Главная страница компании. "*10)+'</p><a href="/zakupki">Закупки</a>',
            base+"zakupki":"<p>"+("Публичный список закупок. "*10)+'</p><a href="/notice?id=43210&amp;utm_source=test">Изготовление валов</a>',
            base+"notice?id=43210":"<p>"+("Требуется изготовление валов по чертежам. Приём предложений до 31.12.2099. "*4)+"</p>"}
        def fetch(url):
            seen.append(url)
            return pages[url]
        r=check_source("test",base,fetch,{}, {})
        self.assertIn(base+"notice?id=43210",seen)
        self.assertEqual(r["observed_signals"],1)
        self.assertEqual(r["pages_read"],3)
    def test_redirect_relative_resolution(self):
        base="https://example.org/start"
        target="https://www.example.org/folder/index"
        seen=[]
        def fetch(url):
            seen.append(url)
            if url==base:
                return "<p>"+("Информация компании. "*10)+'</p><a href="zakupki">Закупки</a>', target
            return "<p>"+("Информация компании. "*10)+"</p>"
        check_source("test",base,fetch,{}, {})
        self.assertIn("https://www.example.org/folder/zakupki",seen)
    def test_source_retry_next_slot(self):
        failed=selected_sources(0)[-1][0]
        meta={"slot":6,"group":0,"registry_size":len(SOURCES),"failed_sources":[failed]}
        picked,_,mode=plan(meta,7,True)
        self.assertEqual(mode,"rotation_recovery")
        self.assertIn(selected_sources(0)[-1],picked)
        self.assertEqual(len(picked),len(selected_sources(1))+1)
        self.assertEqual(plan(meta,6,True)[0],())
    def test_no_zero_on_unread(self):
        def blocked(_): raise urllib.error.HTTPError("https://example.org/",403,"forbidden",{},None)
        r=check_source("test","https://example.org/start",blocked,{}, {})
        self.assertIsNone(r["observed_signals"])
        self.assertIsNone(r["new_or_changed_observed_signals"])
        self.assertEqual(len(r["checks"]),1)
    def test_rotation_reaches_later_links(self):
        base="https://example.org/"
        seen=[]
        def fetch(url):
            seen.append(url)
            html="<p>"+("Публичная информация о компании. "*10)+"</p>"
            if url==base:
                html+="".join(f'<a href="/zakupki/{n:04d}">Закупки {n}</a>' for n in range(10))
            return html
        state={}
        first=check_source("test",base,fetch,{},state)
        first_seen=set(seen)
        self.assertTrue(first["budget_exhausted"])
        seen.clear()
        second_state=dict(state)
        check_source("test",base,fetch,state,second_state)
        self.assertTrue(set(seen)-first_seen)
        covered=first_seen | set(seen)
        seen.clear()
        check_source("test",base,fetch,second_state,{})
        self.assertEqual(len(covered | set(seen)),11)

    def test_unreceived_document_remains_pending(self):
        html="<p>"+("Требуется изготовление валов по чертежам. "*5)+"</p><a href='/drawing.zip'>Чертежи</a>"
        r=check_source("test","https://example.org/",lambda _:html,{}, {},lambda _:(b"<html>not a zip</html>","text/html"))
        self.assertEqual(r["checks"][0]["documents_pending"],1)

    def test_candidate_handoff_identifies_source(self):
        sources=[{"source":"test","checks":[{"stream":"Б","content_sha256":"a","route_sha256":"b","documents_pending":1}]}]
        self.assertEqual(candidate_source_ids(sources),{"А":[],"Б":["test"]})

    def test_counts(self):
        records=[{"checks":[{"stream":"А","content_sha256":"a"},{"stream":"А","content_sha256":"a"},{"stream":"Б","content_sha256":"b"},{}]}]
        self.assertEqual(totals(records),{"А":1,"Б":1})


if __name__=="__main__":
    if "--self-test" in sys.argv:
        unittest_main(argv=[sys.argv[0]])
    else:
        sys.exit(run())

