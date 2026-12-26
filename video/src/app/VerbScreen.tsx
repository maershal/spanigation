import {TENER_PRETERITE} from '../content';
import {mix, useSpring} from '../motion';
import {APP, DISPLAY} from '../theme';
import {Icon, TenseTile} from './Phone';

/** The entry of a verb in „Biblioteka”, with one tense open. */
export const VerbScreen = () => (
  <>
    <div style={{display: 'flex', alignItems: 'center', gap: 12, padding: '8px 16px 0'}}>
      <Icon name="back" />
      <div style={{flex: 1}}>
        <div style={{fontFamily: DISPLAY, fontWeight: 800, fontSize: 28, lineHeight: 1.1}}>tener</div>
        <div style={{display: 'flex', alignItems: 'center', gap: 10, color: APP.secondary, fontSize: 15}}>
          mieć
          <span style={{display: 'flex', alignItems: 'center', gap: 4, color: APP.error, border: `1.5px solid ${APP.error}`, borderRadius: 9, padding: '0 7px', fontSize: 13, fontWeight: 600}}>
            <Icon name="irregular" size={13} />Nieregularny
          </span>
        </div>
      </div>
      <Icon name="star" color={APP.primary} />
    </div>
    <div style={{display: 'flex', gap: 6, padding: '12px 14px 8px', fontWeight: 600, fontSize: 14, textAlign: 'center'}}>
      {['Oznajmujący', 'Łączący', 'Inne'].map((tab, i) => (
        <span key={tab} style={{flex: 1, padding: '10px 0', borderRadius: 16, background: i ? APP.card : APP.selection, boxShadow: i ? undefined : `inset 0 -3px ${APP.primary}`}}>{tab}</span>
      ))}
    </div>
    <Tense name="Presente" />
    <div style={{background: APP.card, borderRadius: 24, margin: '0 14px 8px', padding: '10px 16px 4px'}}>
      <div style={{display: 'flex', alignItems: 'center', gap: 10, fontWeight: 700, fontSize: 16, lineHeight: 1.2, paddingBottom: 8}}>
        <TenseTile tense="preterite" background={APP.primary} />
        <span>Pretérito perfecto simple (indefinido)</span>
      </div>
      {TENER_PRETERITE.map(([person, form], i) => <Row key={form} person={person} form={form} at={8 + i * 6} />)}
    </div>
    <Tense name="Pretérito imperfecto" />
    <Tense name="Pretérito perfecto compuesto" />
  </>
);

const Row = ({person, form, at}: {person: string; form: string; at: number}) => {
  const s = useSpring(at);
  return (
    <div style={{display: 'flex', alignItems: 'center', height: 44, borderTop: `1px solid ${APP.idle}`, fontSize: 15, whiteSpace: 'nowrap'}}>
      <Icon name="right" size={18} color={APP.secondary} style={{marginRight: 2}} />{person}
      <span style={{marginLeft: 'auto', fontFamily: DISPLAY, fontWeight: 800, fontSize: 20, color: APP.primary, transform: `translateX(${mix(s, 160, 0)}px)`, visibility: s > 0 ? 'visible' : 'hidden'}}>{form}</span>
    </div>
  );
};

const Tense = ({name}: {name: string}) => (
  <div style={{display: 'flex', alignItems: 'center', gap: 8, background: APP.card, borderRadius: 24, margin: '0 14px 8px', padding: '9px 12px', fontWeight: 700, fontSize: 15.5, lineHeight: 1.2}}>
    <Icon name="right" size={20} /><span style={{flex: 1}}>{name}</span>
    <span style={{border: `1.5px solid ${APP.secondary}`, color: APP.secondary, borderRadius: 15, padding: '7px 10px', fontSize: 13, fontWeight: 600, whiteSpace: 'nowrap'}}>? O czasie</span>
  </div>
);
