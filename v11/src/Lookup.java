package sk.fsd.v11;
import java.util.*;
import java.util.concurrent.*;
import static java.util.concurrent.TimeUnit.*;

// Each lookup has one deadline, regardless of the number of aliases.
// Only public answers are shared. Authenticated requests stay in Details.
final class Lookup {
    interface Source {
        String search(String q)throws Exception;
        default String webshare(String q)throws Exception{return Webshare.search(q);}
        List<String> titles(String path,String lang)throws Exception;
    }
    static final Lookup live=new Lookup(new Source(){
        public String search(String q)throws Exception{return Search.fetch(q);}
        public List<String> titles(String path,String lang)throws Exception{return Titles.read(path,lang);}
    });
    private static ThreadPoolExecutor pool(int n){
        ThreadPoolExecutor p=new ThreadPoolExecutor(n,n,5,SECONDS,new ArrayBlockingQueue<Runnable>(12),
            r->{Thread t=new Thread(r,"FSD-lookup");t.setDaemon(true);return t;});
        p.allowCoreThreadTimeOut(true);return p;
    }
    final Source source;
    private volatile long generation;
    final ThreadPoolExecutor fs=pool(4),ws=pool(3),meta=pool(3);
    Lookup(Source source){this.source=source;}
    private final class Job<T> extends FutureTask<T>{
        volatile long until=Long.MAX_VALUE;
        final boolean page;
        Job(Callable<T> read,boolean page){super(read);this.page=page;}
        T value(){
            if(!isDone())return null;
            try{return get();}catch(Exception ignored){return null;}
        }
        protected void done(){
            T val=value();
            boolean empty=val==null||(val instanceof List&&((List<?>)val).isEmpty());
            long ttl=empty?(page?3:15):page?120:21600;
            if(val instanceof String&&((String)val).length()>300000)ttl=0;
            until=System.nanoTime()+SECONDS.toNanos(ttl);
            synchronized(Lookup.this){Lookup.this.notifyAll();}
        }
    }
    final Map<String,Job<String>> pages=new LinkedHashMap<>();
    final Map<String,Job<List<String>>> names=new LinkedHashMap<>();
    private synchronized <T> Job<T> cached(Map<String,Job<T>> map,String key,Callable<T> read,boolean page){
        Job<T> old=map.get(key);
        if(old!=null&&old.until>System.nanoTime())return old;
        Job<T> job=new Job<>(read,page);
        if(map.size()>=(page?14:128))map.remove(map.keySet().iterator().next());
        map.put(key,job);
        try{(page?(key.startsWith("ws:")?ws:fs):meta).execute(job);}catch(RejectedExecutionException e){job.cancel(false);}
        return job;
    }
    synchronized void clear(){
        generation++;
        for(Job<?> j:pages.values())j.cancel(true);
        for(Job<?> j:names.values())j.cancel(true);
        pages.clear();names.clear();fs.purge();ws.purge();meta.purge();Titles.clear();
    }
    private Job<List<String>> titles(String path,String lang){
        return cached(names,path+"?"+lang,()->source.titles(path,lang),false);
    }
    void warm(int id,boolean show){
        if(id<=0)return;
        String path=(show?"/tv/":"/movie/")+id;
        titles(path,"sk-SK");titles(path,"cs-CZ");
    }
    private final class Work extends LinkedHashMap<String,Job<String>> {
        final boolean fast,web;
        final Set<String> terms=new HashSet<>();
        final Set<Job<String>> webJobs=new HashSet<>();
        Work(boolean fast,boolean web){this.fast=fast;this.web=web;}
    }
    private void add(Work work,String q){
        // The Kodi endpoint may return an empty page for accented queries.
        // Fold the search term only, keep the original spelling on cards.
        String term=Cards.MARKS.matcher(java.text.Normalizer.normalize(q,java.text.Normalizer.Form.NFD)).replaceAll("");
        String key=Cards.norm(term);
        if(key.isEmpty()||work.terms.size()>=4||!work.terms.add(key))return;
        if(work.fast)work.put(key,cached(pages,key,()->source.search(term),true));
        if(work.web){
            Job<String> job=cached(pages,"ws:"+key,()->source.webshare(term),true);
            work.put("ws:"+key,job);work.webJobs.add(job);
        }
    }
    private void expand(Work work,Cards.Target target){
        for(Map.Entry<String,String> alias:target.names.entrySet()){
            if(!alias.getKey().equals(target.key)){add(work,alias.getValue());break;}
        }
        add(work,target.title);
    }
    // A slow title page must not delay a usable list. Continue only the
    // outstanding public queries, never playback or paid header checks.
    private void finishLater(Cards.Target t,List<Job<List<String>>> pending,Job<List<String>> episode,
                             Work work,long version){
        if(pending.isEmpty()||work.terms.size()>=4)return;
        List<Job<List<String>>> titles=new ArrayList<>(pending);
        titles.remove(episode);
        if(titles.isEmpty())return;
        try{
            meta.execute(()->{
                for(Job<List<String>> job:titles){
                    List<String> values;
                    try{values=job.get(18,SECONDS);}
                    catch(InterruptedException ex){Thread.currentThread().interrupt();return;}
                    catch(Exception ignored){continue;}
                    if(values==null)continue;
                    synchronized(Lookup.this){
                        if(version!=generation)return;
                        for(String s:values)if(!s.isEmpty()&&s.length()<=140)add(work,t.query(s));
                    }
                }
            });
        }catch(RejectedExecutionException ignored){}
    }
    private synchronized void pause(long nanos)throws InterruptedException{
        if(nanos>0)NANOSECONDS.timedWait(this,Math.min(nanos,MILLISECONDS.toNanos(35)));
    }
    List<Cards.Pick> find(Cards.Target t)throws Exception{
        return find(t,null);
    }
    List<Cards.Pick> find(Cards.Target t,java.util.function.Consumer<List<Cards.Pick>> early)throws Exception{
        return find(t,true,false,early);
    }
    List<Cards.Pick> find(Cards.Target t,boolean fast,boolean web,java.util.function.Consumer<List<Cards.Pick>> early)throws Exception{
        long version=generation;
        long start=System.nanoTime(),limit=start+SECONDS.toNanos(9);
        boolean show=t.episode>=0;
        String path=(show?"/tv/":"/movie/")+t.id;
        Work work=new Work(fast,web);
        add(work,t.query());
        String animation=EpisodeEdit.animationBase(t);
        if(!animation.isEmpty())add(work,animation+" animovany");
        List<Job<List<String>>> translations=new ArrayList<>();
        Job<List<String>> episodeJob=null;
        if(t.id>0){
            translations.add(titles(path,"sk-SK"));
            translations.add(titles(path,"cs-CZ"));
            if(show){
                episodeJob=titles(path+"/season/"+t.season+"/episode/"+t.episode+"/translations","");
                translations.add(episodeJob);
            }
        }
        boolean seekLast=!t.recent.isEmpty()&&!t.recent.startsWith("skt/")&&(t.recent.startsWith("ws/")?web:fast);
        long cutoff=limit;
        Set<Job<String>> read=new HashSet<>();
        List<String> raw=new ArrayList<>(),wsRaw=new ArrayList<>();
        List<Cards.Pick> result=Collections.emptyList();
        boolean dirty=false,expanded=false;
        int scheduledNames=0;
        while(true){
            if(version!=generation)return Collections.emptyList();
            for(Iterator<Job<List<String>>> it=translations.iterator();it.hasNext();){
                Job<List<String>> j=it.next();
                if(!j.isDone())continue;
                boolean episode=j==episodeJob;
                it.remove();
                List<String> values=j.value();
                if(values==null)continue;
                for(String s:values){
                    if(episode)t.episodeName(s);else t.alias(s);
                }
                dirty=true;
            }
            if(t.names.size()!=scheduledNames){
                scheduledNames=t.names.size();
                for(String s:t.names.values()){
                    // Keep one slot for non-canonical releases, even with multiple translations.
                    if(show&&work.terms.size()>=3)break;
                    add(work,t.query(s));
                }
            }
            for(Job<String> job:work.values())if(job.isDone()&&read.add(job)){
                if(job.value()!=null){(work.webJobs.contains(job)?wsRaw:raw).add(job.value());dirty=true;}
            }
            boolean finished=translations.isEmpty()&&read.size()==work.size();
            long now=System.nanoTime();
            if(dirty&&(finished||now>=cutoff||cutoff==limit&&(!raw.isEmpty()||!wsRaw.isEmpty()))){
                result=Cards.select(t,raw,wsRaw);dirty=false;
                if(!result.isEmpty()&&!finished&&now<cutoff&&early!=null){
                    early.accept(result.subList(0,Math.min(4,result.size())));
                    early=null;
                }
                if(!result.isEmpty()){
                    // A tentative yearless Webshare hit must not crowd out a confirmed match.
                    boolean waiting=seekLast&&!result.get(0).last;
                    boolean both=fast&&web&&(raw.isEmpty()||wsRaw.isEmpty());
                    boolean confirmed=result.stream().anyMatch(p->!p.needsDuration);
                    long grace=waiting?1700:!confirmed?1100:both?700:result.size()>=4?200:500;
                    cutoff=Math.min(cutoff,now+MILLISECONDS.toNanos(grace));
                }
            }
            // Do not wait for a slow episode translation before the title-only search.
            if(show&&!expanded&&result.isEmpty()&&read.size()==work.size()&&
                translations.size()==1&&translations.get(0)==episodeJob){
                expand(work,t);
            }
            if(finished||now>=cutoff){
                if(!result.isEmpty()||!show||now>=limit||work.terms.size()>=4||expanded){
                    finishLater(t,translations,episodeJob,work,version);
                    return result;
                }
                expanded=true;
                expand(work,t);
                cutoff=limit;
                if(read.size()==work.size())return result;
            }
            pause(cutoff-System.nanoTime());
        }
    }
}
