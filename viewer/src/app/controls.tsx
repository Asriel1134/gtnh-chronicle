import type { ReactNode } from 'react'
import { BookOpen, ChevronDown, CircleHelp, Download, FileJson, Film, FolderOpen, FolderKanban, History, ListOrdered, PanelRight, Search, Upload, Waypoints, Workflow, Check, X } from 'lucide-react'
import { Menu } from '@base-ui/react/menu'
import { Button } from '@/components/ui/button'
import { Separator } from '@/components/ui/separator'
import { Select, SelectContent, SelectItem, SelectTrigger, SelectValue } from '@/components/ui/select'
import { Input } from '@/components/ui/input'
import { STAGES, stageLabel } from '@/domain/stage'
import { KIND_LABELS } from '@/domain/labels'
import { shortDate, type Session } from '@/domain/archive'
import { DEFAULT_FILTERS, type Filters } from '@/domain/filter'
import type { Scene } from '@/domain/deriveScenes'

export type View='timeline'|'projects'|'shots'|'events'|'sessions'
export const navItems=[{id:'timeline',title:'发展时间轴',Icon:Workflow},{id:'projects',title:'项目章节',Icon:FolderKanban},{id:'shots',title:'镜头清单',Icon:Film},{id:'events',title:'原始事件',Icon:ListOrdered},{id:'sessions',title:'会话档案',Icon:History}] as const
export function Tool({label,active,onClick,children,disabled}:{label:string;active?:boolean;onClick:()=>void;children:ReactNode;disabled?:boolean}){
  return <Button variant={active?'secondary':'ghost'} size="icon" type="button" title={label} aria-label={label} aria-pressed={active} onClick={onClick} disabled={disabled}>{children}</Button>
}
type Action={label:string;detail?:string;Icon:typeof Film;action:()=>void;disabled?:boolean}
export function ActionMenu({label,icon:Icon,items,primary=false,disabled=false}:{label:string;icon:typeof Film;items:Action[];primary?:boolean;disabled?:boolean}){
  return <Menu.Root>
    <Menu.Trigger disabled={disabled} render={<Button variant={primary?'default':'ghost'} size="sm" className="gap-1.5 leading-none" aria-label={label}/>}>
      <Icon className="size-3.5 shrink-0"/><span className="inline-flex h-4 items-center leading-4 action-text">{label}</span><ChevronDown className="size-3 shrink-0"/>
    </Menu.Trigger>
    <Menu.Portal><Menu.Positioner align="end" sideOffset={6} className="z-50 isolate">
      <Menu.Popup className="min-w-52 max-h-[calc(100dvh-100px)] overflow-y-auto rounded-lg border bg-popover p-1 text-popover-foreground shadow-md outline-none">
        {items.map(({label,detail,Icon,action,disabled})=><Menu.Item key={label} disabled={disabled} label={label} onClick={action} className="flex min-h-9 cursor-default items-center gap-2.5 rounded-md px-2.5 py-2 text-sm outline-none data-[highlighted]:bg-accent data-[highlighted]:text-accent-foreground data-disabled:opacity-45">
          <Icon className="size-4 shrink-0" aria-hidden/><span className="min-w-0 flex-1"><span className="block font-medium">{label}</span>{detail&&<span className="block text-xs text-muted-foreground">{detail}</span>}</span>
        </Menu.Item>)}
      </Menu.Popup>
    </Menu.Positioner></Menu.Portal>
  </Menu.Root>
}
export function Header({view,onView,onFiles,onFolder,onAnnotations,onExport,onExportAnnotations,onSummary,onClear,onHelp,panel,onPanel,hasEvents,busy,selected}:{view:View;onView:(view:View)=>void;onFiles:()=>void;onFolder:()=>void;onAnnotations:()=>void;onExport:(selected:boolean)=>void;onExportAnnotations:()=>void;onSummary:()=>void;onClear:()=>void;onHelp:()=>void;panel:boolean;onPanel:()=>void;hasEvents:boolean;busy:boolean;selected:boolean}){
  return <header className="float-top" aria-label="Chronicle 工作区">
    <div className="float-panel brand-control"><div className="flex items-center gap-2 h-8 px-2.5"><Film className="size-4" aria-hidden/><b className="text-sm font-semibold">GTNH Chronicle</b><span className="version-label text-xs text-muted-foreground">2.2</span></div><Separator orientation="vertical" className="!h-5"/><Tool label="使用指南" onClick={onHelp}><CircleHelp/></Tool></div>
    <nav className="float-panel section-nav" aria-label="主导航">
      {navItems.map(({id,title,Icon})=><Button key={id} variant={view===id?'secondary':'ghost'} aria-current={view===id?'page':undefined} size="sm" className="inline-flex items-center justify-center leading-none" onClick={()=>onView(id)}><Icon className="block size-3.5 shrink-0" aria-hidden/><span className="inline-flex h-4 items-center leading-4">{title}</span></Button>)}
    </nav>
    <div className="float-panel global-tools">
      <ActionMenu label="导入" icon={Upload} primary disabled={busy} items={[{label:'选择日志文件',detail:'可一次选择多个 .jsonl 文件',Icon:FileJson,action:onFiles},{label:'选择记录文件夹',detail:'扫描所有子目录的 .jsonl 日志',Icon:FolderOpen,action:onFolder},{label:'导入项目批注',detail:'载入此前导出的批注 JSON',Icon:BookOpen,action:onAnnotations},{label:'卸载当前档案',detail:'清空本页，不删除原始文件',Icon:X,action:onClear,disabled:!hasEvents}]}/>
      <ActionMenu label="导出" icon={Download} disabled={!hasEvents} items={[{label:'导出已筛选镜头清单',Icon:Waypoints,action:()=>onExport(false)},{label:'导出当前片段',Icon:Film,action:()=>onExport(true),disabled:!selected},{label:'导出发展摘要',Icon:History,action:onSummary},{label:'导出项目批注',Icon:BookOpen,action:onExportAnnotations}]}/>
      <Separator orientation="vertical" className="!h-5"/>
      <Tool label="详细信息" active={panel} onClick={onPanel} disabled={!hasEvents}><PanelRight/></Tool>
    </div>
  </header>
}
export function FilterBar({filters,update,sessions,projects,counts,total,matched,inputRef,busy}:{filters:Filters;update:(next:Filters)=>void;sessions:Session[];projects:string[];counts:Record<Scene['kind'],number>;total:number;matched:number;inputRef:React.RefObject<HTMLInputElement|null>;busy:boolean}){
  const set=(value:Partial<Filters>)=>update({...filters,...value})
  const clean=Object.keys(DEFAULT_FILTERS).every(key=>filters[key as keyof Filters]===DEFAULT_FILTERS[key as keyof Filters])
  const categoryItems=[{label:'全部类别',value:'all'},...Object.entries(KIND_LABELS).map(([value,label])=>({value,label:`${label} (${counts[value as Scene['kind']]||0})`}))] as const
  const sessionItems=[{label:'全部会话',value:'all'},...sessions.map(s=>({value:s.id,label:`${shortDate(s.start)} · ${s.events.length} 项`}))] 
  const stageItems=[{label:'全部阶段线索',value:'all'},{label:'未知阶段',value:'unknown'},...STAGES.map(stage=>({label:stageLabel(stage),value:stage}))]
  const projectItems=[{label:'全部项目',value:'all'},{label:'未归类',value:'untagged'},...projects.map(name=>({value:'project:'+name,label:name}))]
  return <div className="filter-bar float-panel" role="search" aria-label="筛选记录">
    <div className="relative search-field"><Search className="pointer-events-none absolute left-2.5 top-2 size-4 text-muted-foreground"/><Input ref={inputRef} aria-label="搜索记录" className="pl-8 pr-8" placeholder="搜索方块、任务、坐标…" value={filters.query} onChange={e=>set({query:e.target.value})}/>{filters.query&&<Button size="icon-xs" variant="ghost" className="absolute right-1 top-1" title="清除搜索" aria-label="清除搜索" onClick={()=>set({query:''})}><X/></Button>}</div>
    <Select value={filters.session} items={sessionItems} onValueChange={value=>{if(value!==null)set({session:value})}}><SelectTrigger aria-label="会话筛选" className="filter-session"><SelectValue/></SelectTrigger><SelectContent>{sessionItems.map(({label,value})=><SelectItem key={value} value={value}>{label}</SelectItem>)}</SelectContent></Select>
    <Select value={filters.kind} items={categoryItems} onValueChange={value=>{if(value!==null)set({kind:value as Filters['kind']})}}><SelectTrigger aria-label="类别筛选"><SelectValue/></SelectTrigger><SelectContent>{categoryItems.map(({label,value})=><SelectItem key={value} value={value}>{label}</SelectItem>)}</SelectContent></Select>
    <Select value={filters.stage} items={stageItems} onValueChange={value=>{if(value!==null)set({stage:value})}}><SelectTrigger aria-label="阶段线索筛选"><SelectValue/></SelectTrigger><SelectContent>{stageItems.map(({label,value})=><SelectItem key={value} value={value}>{label}</SelectItem>)}</SelectContent></Select>
    <Select value={filters.project} items={projectItems} onValueChange={value=>{if(value!==null)set({project:value})}}><SelectTrigger aria-label="项目筛选" className="filter-project"><SelectValue/></SelectTrigger><SelectContent>{projectItems.map(({label,value})=><SelectItem key={value} value={value}>{label}</SelectItem>)}</SelectContent></Select>
    <Button variant={filters.linkedOnly?'secondary':'ghost'} size="sm" aria-pressed={filters.linkedOnly} title="仅显示含有可定位回放时间的片段" onClick={()=>set({linkedOnly:!filters.linkedOnly})}>{filters.linkedOnly?<Check/>:<Film/>}<span>有回放</span></Button>
    {!clean&&<Button variant="ghost" size="sm" aria-label="重置筛选" onClick={()=>update({...DEFAULT_FILTERS})}><X/>重置</Button>}
    <Separator orientation="vertical" className="!h-5 filter-divider"/>
    <span className="filter-count text-xs px-2 tabular-nums text-muted-foreground whitespace-nowrap" role="status">{busy?'读取中…':`${matched} / ${total} 片段`}</span>
  </div>
}
